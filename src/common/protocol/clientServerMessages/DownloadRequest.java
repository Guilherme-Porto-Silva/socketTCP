package common.protocol.clientServerMessages;

import common.protocol.messageCommon.Message;
import common.protocol.messageCommon.MessageType;

/**
 * Requisição de download. Enviada pelo cliente pelo socket de chat.
 * Os bytes do arquivo serão enviados pelo servidor pelo socket de arquivos.
 *
 * @param fileName Nome do arquivo desejado
 */
public record DownloadRequest(String fileName) implements Message {

    public DownloadRequest {

        if (fileName == null || fileName.isBlank())

            throw new IllegalArgumentException("Nome do arquivo não pode ser vazio");
    }

    @Override public MessageType getType () { return MessageType.DOWNLOAD_REQUEST; }
}