package server;

import java.nio.file.Path;

/**
 * Configurações do servidor de chat.
 */
public record ServerConfig (int chatPort, int filePort, Path filesDirectory, Path logFile, int bufferSize) {

    public ServerConfig {

        if (chatPort <= 0 || chatPort > 65535)

            throw new IllegalArgumentException("Porta de chat inválida: " + chatPort);

        if (filePort <= 0 || filePort > 65535)

            throw new IllegalArgumentException("Porta de arquivos inválida: " + filePort);

        if (filesDirectory == null)

            throw new IllegalArgumentException("Diretório de arquivos não pode ser nulo");

        if (logFile == null)

            throw new IllegalArgumentException("Arquivo de log não pode ser nulo");

        if (bufferSize < 8 * 1024 || bufferSize > 16 * 1024)

            throw new IllegalArgumentException("Buffer deve estar entre 8 KB e 16 KB");
    }

    public static ServerConfig defaultConfig () {

        return new ServerConfig(
                12345,
                12346,
                Path.of("server_files"),
                Path.of("server.log"),
                16 * 1024
        );
    }
}