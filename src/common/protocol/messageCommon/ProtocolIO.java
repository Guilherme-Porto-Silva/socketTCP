package common.protocol.messageCommon;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Utilitário de I/O para o canal de arquivos.
 * Lê linhas JSON sem buffer extra (para não engolir bytes binários) e escreve mensagens.
 */
public final class ProtocolIO {

    private ProtocolIO () {}

    /**
     * Lê uma linha do InputStream, ignorando o '\r' do CRLF.
     * Retorna null se o stream terminou antes de qualquer caractere.
     */
    public static String readLine(InputStream in) throws IOException {

        ByteArrayOutputStream buffer = new ByteArrayOutputStream();

        int b = in.read();

        if (b == -1) return null;

        while (b != -1 && b != '\n') {

            if (b != '\r') buffer.write(b);

            b = in.read();
        }

        return buffer.toString(StandardCharsets.UTF_8);
    }

    /**
     * Serializa uma mensagem e a envia como uma linha JSON no stream.
     */
    public static void writeMessage (OutputStream out, Message message) throws IOException {

        String json = JsonCodec.serialize(message);

        out.write(json.getBytes(StandardCharsets.UTF_8));

        out.write('\n');

        out.flush();
    }
}