package common.exception;

/**
 * Erros durante transferência de arquivo (upload ou download).
 * Exemplos: conexão caiu no meio, disco cheio, arquivo corrompido.
 */
public class TransferException extends ChatException {
    
    public TransferException (String message) {
        super(message);
    }
    
    public TransferException (String message, Throwable cause) {
        super(message, cause);
    }

    public TransferException () {

        super("Oxcorreu um erro durante o processo de baixar o arquivo.");
    }
}
