package task2;

public class OcpDemo {
    public static void main(String[] args) { run(); }

    public static void run() {
        ShippingCalculator calculator = new ShippingCalculator();
        System.out.println("Standard shipping: " + calculator.calculate(new StandardShipping(), 10));
        System.out.println("Express shipping: " + calculator.calculate(new ExpressShipping(), 10));
    }
}

interface ShippingCostStrategy {
    double calculate(double weightKg);
}

class StandardShipping implements ShippingCostStrategy {
    @Override public double calculate(double weightKg) { return 5.0 + weightKg; }
}

class ExpressShipping implements ShippingCostStrategy {
    @Override public double calculate(double weightKg) { return 12.0 + weightKg * 2.0; }
}

class ShippingCalculator {
    double calculate(ShippingCostStrategy strategy, double weightKg) {
        if (weightKg < 0) throw new IllegalArgumentException("Weight cannot be negative");
        return strategy.calculate(weightKg);
    }
}
