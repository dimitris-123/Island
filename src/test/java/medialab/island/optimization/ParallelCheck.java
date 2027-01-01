package medialab.island.optimization;

import java.nio.file.Path;
import java.util.*;
import medialab.island.io.*;
import medialab.island.model.*;

public final class ParallelCheck {
    private ParallelCheck() {}
    private static void test(boolean condition,String message) {
        if (!condition) throw new AssertionError(message);
    }
    public static void main(String[] args) throws Exception {
        for (String id:List.of("a","b")) {
            Scenario scenario=ScenarioLoader.load(Path.of("medialab/scenarios",id));
            for (var method:ResultStore.Method.values()) {
                boolean exact=method==ResultStore.Method.EXHAUSTIVE;
                var baseline=exact?ExhaustiveSearch.solve(scenario).top():HeuristicSearch.solve(scenario).top();
                List<SearchJob.Point> trace=null;
                for (int n:List.of(1,4)) {
                    var job=new SearchJob(scenario,method,n);
                    var t=new Thread(job);
                    t.start();
                    long count=0;
                    while (t.isAlive()) {
                        var progress=job.snapshot();
                        test(progress.evaluated()>=count,"progress");
                        count=progress.evaluated();
                        t.join(10);
                    }
                    var result=job.snapshot();
                    test(result.state()==SearchJob.State.FINISHED && result.fraction()==1,"finish "+result.error());
                    test(result.evaluated()==(exact?(id.equals("a")?348:7524):(id.equals("a")?96:152)),"evaluated");
                    if (exact) test(result.skipped().longValue()+result.evaluated()==result.total().longValue(),"coverage");
                    test(result.rows().size()==baseline.size(),"top");
                    for (int i=0;i<baseline.size();i++) {
                        var x=result.rows().get(i);
                        var y=baseline.get(i);
                        test(x.annualCost()==y.annualCost() && x.plan().assignments().equals(y.plan().assignments()),"rank");
                    }
                    if (trace!=null) test(trace.equals(result.points()),"different history");
                    trace=result.points();
                    test(trace.getLast().cost()==baseline.getFirst().annualCost(),"trace");
                    System.out.printf("%s %s %d threads OK %d/%d%n",id,method,n,result.accepted(),result.evaluated());
                }
            }
            if (id.equals("b")) {
                var job=new SearchJob(scenario,ResultStore.Method.EXHAUSTIVE,2);
                Thread t=new Thread(job);
                t.start();
                while (job.snapshot().evaluated()<3 && t.isAlive()) Thread.sleep(1);
                job.cancel(); t.join(5000);
                test(!t.isAlive() && job.snapshot().state()==SearchJob.State.CANCELLED,"cancel");
                test(Thread.getAllStackTraces().keySet().stream().noneMatch(w->w.isAlive()&&w.getName().equals("island-evaluator")),"leak");
            }
        }
        System.out.println("OK: parallel rankings, progress, history and cancellation.");
    }
}
