package common.protocol.clientServerMessages;

import common.protocol.messageCommon.Message;
import common.protocol.messageCommon.MessageType;

/**
 * Requisição de upload. Enviada pelo cliente pelo socket de chat.
 * Os bytes do arquivo serão enviados depois pelo socket de arquivos.
 *
 * @param fileName Nome do arquivo
 * @param fileSize Tamanho do arquivo em bytes
 */
public record UploadRequest (String fileName, long fileSize) implements Message {

    public UploadRequest {

        if (fileName == null || fileName.isBlank()) throw new IllegalArgumentException("Nome do arquivo não pode ser vazio");

        if (fileSize < 0) throw new IllegalArgumentException("Tamanho do arquivo não pode ser negativo");
    }

    @Override public MessageType getType () { return MessageType.UPLOAD_REQUEST; }
}