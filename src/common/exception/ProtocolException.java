package common.exception;

/**
 * Erros relacionados ao protocolo de comunicação.
 * Exemplos: mensagem malformada, comando inválido, JSON inválido.
 */
public class ProtocolException extends ChatException {
    
    public ProtocolException (String message) {
        super(message);
    }
    
    public ProtocolException (String message, Throwable cause) {
        super(message, cause);
    }

    public ProtocolException () {

        super("Houve algum problema relacionado ao protocolo de comunicação.");
    }
}
