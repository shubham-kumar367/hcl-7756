package task4;

import java.util.ArrayList;
import java.util.List;

public class DipDemo {
    public static void main(String[] args) { run(); }

    public static void run() {
        FakeNotifier notifier = new FakeNotifier();
        UserService users = new UserService(new UserValidator(), new InMemoryUserRepository(), notifier);
        users.register("test@example.com", "Test User");
        if (notifier.messages.size() != 1) throw new AssertionError("Expected one notification");
        System.out.println("Fake notifier received: " + notifier.messages.get(0));
    }
}

class UserService {
    private final UserValidator validator;
    private final UserRepository repository;
    private final Notifier notifier;

    UserService(UserValidator validator, UserRepository repository, Notifier notifier) {
        this.validator = validator;
        this.repository = repository;
        this.notifier = notifier;
    }

    void register(String email, String name) {
        validator.validate(email, name);
        repository.save(email, name);
        notifier.notify("Welcome, " + name + "!");
    }
}

class UserValidator {
    void validate(String email, String name) {
        if (email == null || !email.contains("@")) throw new IllegalArgumentException("Invalid email");
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Name is required");
    }
}

interface UserRepository { void save(String email, String name); }

class InMemoryUserRepository implements UserRepository {
    @Override public void save(String email, String name) { /* Deliberately kept in memory for this demo. */ }
}

interface Notifier { void notify(String message); }

class FakeNotifier implements Notifier {
    final List<String> messages = new ArrayList<>();
    @Override public void notify(String message) { messages.add(message); }
}
