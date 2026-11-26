package common.exception;

/**
 * Erros relacionados à conexão de rede.
 * Exemplos: servidor indisponível, conexão perdida, timeout.
 */
public class ConnectionException extends ChatException {
    
    public ConnectionException (String message) {
        super(message);
    }
    
    public ConnectionException (String message, Throwable cause) {
        super(message, cause);
    }

    public ConnectionException () {

        super("Ocorreu um erro relacionado à rede.");
    }
}