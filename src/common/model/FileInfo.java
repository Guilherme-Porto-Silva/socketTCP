package common.model;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Representa um arquivo hospedado no servidor.
 * Utilizado pelo FileRegistry e pelas mensagens FileListMessage.
 */
public record FileInfo (String name, long fileSize, String authorNickname, long uploadTimestampMillis) {

    public FileInfo {

        if (name == null || name.isBlank()) throw new IllegalArgumentException("Nome do arquivo não pode ser vazio");

        if (fileSize < 0) throw new IllegalArgumentException("Tamanho do arquivo não pode ser negativo");

        if (authorNickname == null || authorNickname.isBlank()) throw new IllegalArgumentException("Nickname do autor não pode ser vazio");
    }

    /**
     * Retorna a data de upload formatada como "dd/MM/yyyy HH:mm".
     */
    public String formattedUploadTime () {

        LocalDateTime dateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(uploadTimestampMillis), ZoneId.systemDefault());

        return dateTime.format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
    }
}