package rpg.hero.domain.exception;

public abstract class DomainException extends IllegalArgumentException {
    protected DomainException(String message) {
        super(message);
    }
}
