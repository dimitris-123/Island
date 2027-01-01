package medialab.island.optimization;

import java.math.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import medialab.island.simulation.*;
import medialab.island.io.ResultStore;
import medialab.island.model.*;

/** Παραλληλίζει ανεξάρτητες αξιολογήσεις. Μόνο ο συντονιστής ενημερώνει την κατάταξη. */
public final class SearchJob implements Runnable {
    /** Κατάσταση της εργασίας. */
    public enum State {
        /** Έτοιμη. */
        READY,
        /** Εκτελείται. */
        RUNNING,
        /** Αναμένεται τερματισμός. */
        STOPPING,
        /** Διακόπηκε. */
        CANCELLED,
        /** Ολοκληρώθηκε. */
        FINISHED,
        /** Απέτυχε. */
        FAILED
    }
    /**
     * Σημείο του γραφήματος καλύτερου κόστους.
     * @param evaluated πλήθος αξιολογημένων σχεδίων
     * @param cost καλύτερο ετήσιο κόστος σε ευρώ
     */
    public record Point(long evaluated,double cost) {}
    /**
     * Στιγμιότυπο παρακολούθησης της αναζήτησης.
     * @param state κατάσταση αναζήτησης
     * @param evaluated πλήθος αξιολογημένων σχεδίων
     * @param accepted πλήθος αποδεκτών σχεδίων
     * @param skipped πλήθος σχεδίων που αποκλείστηκαν από το κλάδεμα
     * @param total συνολικοί συνδυασμοί ή null όταν δεν είναι γνωστοί
     * @param points χρονική σειρά βελτιώσεων
     * @param rows αποδεκτές λύσεις σε αύξουσα σειρά κόστους
     * @param limitReached αν η αναζήτηση έφτασε το όριο αξιολογήσεων
     * @param error περιγραφή αποτυχίας ή null
     */
    public record Snapshot(State state,long evaluated,long accepted,BigInteger skipped,BigInteger total,
                           List<Point> points,List<AnnualResult> rows,boolean limitReached,String error) {
        /**
         * Κλάσμα προόδου ή −1 για άγνωστη διάρκεια.
         * @return κλάσμα προόδου ή −1 για άγνωστη διάρκεια
         */
        public double fraction() {
            if (state==State.FINISHED) return 1;
            if (total==null) return -1;
            return new BigDecimal(skipped.add(BigInteger.valueOf(evaluated)))
                    .divide(new BigDecimal(total),MathContext.DECIMAL64).doubleValue();
        }
    }

    private final Scenario scenario;
    private final ResultStore.Method method;
    private final int threads;
    private final TopTen top;

    private final Deque<Future<AnnualResult>> pending=new ArrayDeque<>();
    private ExecutorService pool;
    private volatile boolean cancelled;
    private Thread coordinator;
    private State state=State.READY;
    private BigInteger total, skipped=BigInteger.ZERO;

    private boolean limitReached;
    private String error;


    /**
     * Προετοιμάζει εργασία για μία εκτέλεση σε ξεχωριστό νήμα.
     * @param scenario σενάριο εργασίας
     * @param method μέθοδος αναζήτησης
     * @param threads πλήθος νημάτων αξιολόγησης από 1 έως 32
     * @throws IllegalArgumentException για μη έγκυρη παράμετρο
     */
    public SearchJob(Scenario scenario,ResultStore.Method method,int threads) {
        if (threads<1 || threads>32) throw new IllegalArgumentException("Επίλεξε 1 έως 32 νήματα.");
        this.scenario=scenario;
        this.method=Objects.requireNonNull(method);
        this.threads=threads;
        top=new TopTen(scenario.island().getSites());
    }

    /**
     * Ανεξάρτητο στιγμιότυπο της προόδου και της δεκάδας.
     * @return ανεξάρτητο στιγμιότυπο της προόδου και της δεκάδας
     */
    public synchronized Snapshot snapshot() {
        var ranking = top.result(total, BigInteger.ZERO, limitReached);
        return new Snapshot(state, ranking.evaluated().longValueExact(), ranking.accepted().longValueExact(),
                skipped, total, ranking.history().stream().map(p -> new Point(p.evaluated().longValueExact(), p.annualCost())).toList(),
                ranking.top(), limitReached, error);
    }

    /**
     * Ζητά συνεργατική διακοπή χωρίς αναμονή στο νήμα του καλούντος.
     */
    public synchronized void cancel() {
        if (state==State.READY || state==State.RUNNING) {
            cancelled=true;
            state=state==State.READY?State.CANCELLED:State.STOPPING;
            if (coordinator!=null) coordinator.interrupt();
        }
    }

    void check() {
        if (cancelled || Thread.currentThread().isInterrupted()) throw new CancellationException();
    }

    synchronized void total(BigInteger count) { total=count; }
    synchronized void skip(BigInteger count) { skipped=skipped.add(count); }

    // Η ουρά έχει όριο ώστε να μη δεσμεύεται μνήμη για όλο τον χώρο αναζήτησης.
    void submit(Plan design,Consumer<AnnualResult> consume) {
        check();
        pending.addLast(pool.submit(() -> {
            check();
            return AnnualEvaluator.evaluate(scenario,design);
        }));
        if (pending.size()>=4*threads) collect(consume);
    }

    void flush(Consumer<AnnualResult> consume) {
        while (!pending.isEmpty()) collect(consume);
    }

    private void collect(Consumer<AnnualResult> consume) {
        check();
        try {
            var result=pending.removeFirst().get();
            check();
            consume.accept(result);
            record(result);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new CancellationException();
        } catch (ExecutionException ex) {
            if (ex.getCause() instanceof CancellationException c) throw c;
            throw new IllegalStateException(ex.getCause());
        }
    }

    private synchronized void record(AnnualResult r) {
        top.record(r);
    }

    /**
     * Εκτελεί μία αναζήτηση στο νήμα του καλούντος και τερματίζει την ομάδα αξιολόγησης.
     * Οι επόμενες κλήσεις στο ίδιο αντικείμενο δεν επανεκκινούν την εργασία.
     */
    @Override public void run() {
        synchronized(this) {
            if (state!=State.READY) return;
            coordinator=Thread.currentThread();
            state=State.RUNNING;
        }
        State end=State.FINISHED;
        boolean limited=false;
        String message=null;
        try {
            pool=Executors.newFixedThreadPool(threads,r -> {
                Thread worker=new Thread(r,"island-evaluator");
                worker.setDaemon(true);
                return worker;
            });
            if (method==ResultStore.Method.EXHAUSTIVE) ExhaustiveSearch.runParallel(scenario,this);
            else limited=HeuristicSearch.runParallel(scenario,this);
        } catch (CancellationException ex) {
            end=State.CANCELLED;
        } catch (RuntimeException | StackOverflowError ex) {
            end=State.FAILED;
            message=ex.toString();
        } finally {
            if (pool!=null) {
                pool.shutdownNow();
                boolean interrupted=Thread.interrupted();
                while (!pool.isTerminated()) {
                    try { pool.awaitTermination(100,TimeUnit.MILLISECONDS); }
                    catch (InterruptedException e) { interrupted=true; }
                }
                if (interrupted) Thread.currentThread().interrupt();
            }
            pending.clear();
            synchronized(this) {
                coordinator=null;
                state=cancelled?State.CANCELLED:end;
                error=message;
                limitReached=limited;
            }
        }
    }
}
