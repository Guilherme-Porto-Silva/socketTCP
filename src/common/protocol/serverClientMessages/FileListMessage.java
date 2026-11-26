package common.protocol.serverClientMessages;

import common.model.FileInfo;
import common.protocol.messageCommon.Message;
import common.protocol.messageCommon.MessageType;
import java.util.List;

/**
 * Lista completa de arquivos disponíveis no servidor. Enviada pelo servidor
 * a todos os clientes sempre que a lista muda.
 *
 * @param files Lista de arquivos
 */
public record FileListMessage(List<FileInfo> files) implements Message {

    public FileListMessage {

        if (files == null) throw new IllegalArgumentException("Lista de arquivos não pode ser nula");

        files = List.copyOf(files); // lista imutável
    }

    @Override public MessageType getType () { return MessageType.FILE_LIST; }
}