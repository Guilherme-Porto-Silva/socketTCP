package common.exception;

/**
 * Exceção base para todos os erros do sistema de chat.
 * Permite que a GUI faça catch genérico e exiba a mensagem para o usuário.
 */
public class ChatException extends Exception {
    
    public ChatException (String message) {
        super(message);
    }
    
    public ChatException (String message, Throwable cause) {
        super(message, cause);
    }

    public ChatException () {

        super("Ocorreu um erro relacionado ao chat.");
    }
}