package task3;

import java.util.List;

public class LspIspDemo {
    public static void main(String[] args) { run(); }

    public static void run() {
        List<Bird> birds = List.of(new Sparrow(), new Penguin());
        for (Bird bird : birds) bird.eat();
        new Sparrow().fly();

        Printer printer = new OfficePrinter();
        printer.print("Report");
        new OfficePrinter().scan("Contract");
    }
}

interface Bird { void eat(); }
interface FlyingBird extends Bird { void fly(); }

class Sparrow implements FlyingBird {
    @Override public void eat() { System.out.println("Sparrow eats"); }
    @Override public void fly() { System.out.println("Sparrow flies"); }
}

class Penguin implements Bird {
    @Override public void eat() { System.out.println("Penguin eats"); }
}

interface Printer { void print(String document); }
interface Scanable { void scan(String document); }

class OfficePrinter implements Printer, Scanable {
    @Override public void print(String document) { System.out.println("Printing: " + document); }
    @Override public void scan(String document) { System.out.println("Scanning: " + document); }
}
