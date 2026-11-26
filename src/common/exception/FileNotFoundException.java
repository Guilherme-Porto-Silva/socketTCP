package common.exception;

/**
 * Arquivo solicitado não existe no servidor.
 */
public class FileNotFoundException extends ChatException {
    
    public FileNotFoundException (String message) {
        super(message);
    }
    
    public FileNotFoundException (String message, Throwable cause) {
        super(message, cause);
    }

    public FileNotFoundException () {

        super("Não consegui encontrar um arquivo.");
    }
}
