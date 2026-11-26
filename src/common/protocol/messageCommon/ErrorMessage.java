package common.protocol.messageCommon;

/**
 * Mensagem de erro genérica. Pode ser enviada por ambos os lados.
 * A GUI do cliente exibe a mensagem para o usuário.
 *
 * @param code Código do erro (ex: "NICKNAME_TAKEN", "FILE_NOT_FOUND")
 * @param message Mensagem descritiva do erro
 */
public record ErrorMessage (String code, String message) implements Message {

    public ErrorMessage {

        if (code == null || code.isBlank()) throw new IllegalArgumentException("Código de erro não pode ser vazio");

        if (message == null) throw new IllegalArgumentException("Mensagem de erro não pode ser nula");
    }

    @Override public MessageType getType () { return MessageType.ERROR; }
}