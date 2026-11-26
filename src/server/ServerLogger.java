package server;

import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Logger simples e thread-safe do servidor.
 * Escreve no arquivo de log com timestamp no formato "yyyy-MM-dd HH:mm:ss".
 */
public class ServerLogger {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final Path logFile;

    private final Object lock = new Object();

    public ServerLogger (Path logFile) {

        this.logFile = logFile;

        try {

            Path parent = logFile.toAbsolutePath().getParent();

            if (parent != null) Files.createDirectories(parent);
        }

        catch (IOException e) { System.err.println("Não foi possível criar o diretório do log: " + e.getMessage()); }
    }



    public void log(String message) {

        String line = LocalDateTime.now().format(FORMATTER) + " [INFO] " + message;

        writeLine(line);
    }



    public void error (String message, Throwable error) {

        String line = LocalDateTime.now().format(FORMATTER) + " [ERROR] " + message + " - " + error;

        writeLine(line);
    }



    private void writeLine(String line) {

        synchronized (lock) {

            try (FileWriter fw = new FileWriter(logFile.toFile(), true);

                 BufferedWriter bw = new BufferedWriter(fw);

                 PrintWriter out = new PrintWriter(bw)) { out.println(line); }

            catch (IOException e) { System.err.println("Falha ao escrever no log: " + e.getMessage()); }
        }
    }
}