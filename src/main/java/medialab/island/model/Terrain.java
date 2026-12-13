package medialab.island.model;

public enum Terrain {
    SEA('~'), LAND('.'), MOUNTAIN('^'), SETTLEMENT('H');

    private final char symbol;

    Terrain(char symbol) {
        this.symbol = symbol;
    }

    public char getSymbol() {
        return symbol;
    }

    public static Terrain fromSymbol(char symbol) {
        for (Terrain terrain : values()) {
            if (terrain.symbol == symbol) {
                return terrain;
            }
        }
        throw new IllegalArgumentException("Unknown terrain symbol: " + symbol);
    }
}
