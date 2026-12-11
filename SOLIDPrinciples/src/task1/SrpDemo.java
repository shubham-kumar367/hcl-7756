package task1;

public class SrpDemo {
    public static void main(String[] args) { run(); }

    public static void run() {
        UserService users = new UserService(new UserValidator(), new UserRepository(), new EmailNotifier());
        users.register("ada@example.com", "Ada");
    }
}

class UserService {
    private final UserValidator validator;
    private final UserRepository repository;
    private final EmailNotifier notifier;

    UserService(UserValidator validator, UserRepository repository, EmailNotifier notifier) {
        this.validator = validator;
        this.repository = repository;
        this.notifier = notifier;
    }

    void register(String email, String name) {
        validator.validate(email, name);
        repository.save(email, name);
        notifier.sendWelcome(email, name);
    }
}

class UserValidator {
    void validate(String email, String name) {
        if (email == null || !email.contains("@")) throw new IllegalArgumentException("Invalid email");
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Name is required");
    }
}

class UserRepository {
    void save(String email, String name) { System.out.println("Saved user: " + name + " (" + email + ")"); }
}

class EmailNotifier {
    void sendWelcome(String email, String name) { System.out.println("Welcome email sent to " + email + " for " + name); }
}
