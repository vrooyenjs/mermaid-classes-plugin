package shop;

public record Order(Line line) {
    public Order {}

    protected static void hide() {}

    public int total() {
        return 1;
    }
}
