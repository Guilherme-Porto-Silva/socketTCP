package server.fileStuff;

import common.exception.ProtocolException;
import common.model.FileInfo;
import server.ServerLogger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Gerencia os arquivos do servidor em memória e no disco.
 * Nomes duplicados são renomeados para "nome__envio-N.ext" e nunca sobrescritos.
 * A lista de arquivos só é atualizada depois da transferência completa.
 */
public class FileRegistry {

    private final Path FILES_FOLDER;
    
    private final ServerLogger LOGGER;
    
    private final ConcurrentHashMap<String, FileInfo> FILES_BY_NAME = new ConcurrentHashMap<>();
    
    private final Set<String> REVERSED_NAMES = ConcurrentHashMap.newKeySet();

    
    
    public FileRegistry (Path filesDirectory, ServerLogger logger) throws IOException {
        
        FILES_FOLDER = filesDirectory;
        
        LOGGER = logger;
        
        Files.createDirectories(filesDirectory);
    }

    
    
    /**
     * Gera um nome único para o arquivo e reserva esse nome enquanto a transferência acontece.
     */
    public synchronized String generateUniqueFileName (String originalName) throws ProtocolException {

        if (originalName == null) throw new ProtocolException("Nome do arquivo não pode ser nulo.");

        if (originalName.isBlank()) throw new ProtocolException("Nome do arquivo não pode ser vazio ou conter apenas espaços em branco.");

        if (originalName.contains("/")) throw new ProtocolException("Nome do arquivo não pode conter '/' (barra): isso indicaria um caminho, não um nome de arquivo.");

        if (originalName.contains("\\")) throw new ProtocolException("Nome do arquivo não pode conter '\\' (contra-barra): isso indicaria um caminho, não um nome de arquivo.");

        if (originalName.contains("..")) throw new ProtocolException("Nome do arquivo não pode conter '..' (dois pontos): isso é umatentativa de pathtraversal para acessar diretórios acima do permitido.");

        int dot = originalName.lastIndexOf('.');

        String base = dot > 0? originalName.substring(0, dot) : originalName;

        String extension = dot > 0? originalName.substring(dot) : "";

        String candidate = originalName;

        int counter = 2;

        while (FILES_BY_NAME.containsKey(candidate) || REVERSED_NAMES.contains(candidate)) {

            candidate = base + "__envio-" + counter + extension;

            counter++;
        }

        REVERSED_NAMES.add(candidate);

        return candidate;
    }



    public void addFile (FileInfo file) {

        FILES_BY_NAME.put(file.name(), file);

        REVERSED_NAMES.remove(file.name());

        LOGGER.log("Arquivo registrado: " + file.name());
    }



    public void releaseReservation (String name) { REVERSED_NAMES.remove(name); }

    public FileInfo getFile (String name) { return FILES_BY_NAME.get(name); }

    public List<FileInfo> getFiles () { return List.copyOf(FILES_BY_NAME.values()); }

    public boolean exists (String name) { return FILES_BY_NAME.containsKey(name); }

    public Path resolve (String fileName) { return FILES_FOLDER.resolve(fileName).normalize(); }
}