package client.controller;

import client.ChatClient;

import common.exception.ChatException;
import common.model.FileInfo;
import common.protocol.messageCommon.ErrorMessage;
import common.protocol.messageCommon.Message;
import common.protocol.serverClientMessages.BroadcastMessage;
import common.protocol.serverClientMessages.FileListMessage;
import common.protocol.serverClientMessages.NewFileMessage;
import common.protocol.serverClientMessages.UsersMessage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.swing.SwingUtilities;

/**
 * Controlador do cliente: isola a interface gráfica dos detalhes da rede.
 *
 * <p>Toda a comunicação com o servidor passa pelo {@link ChatClient}. As chamadas que
 * podem bloquear (conectar, enviar mensagem, enviar e baixar arquivo) rodam fora da
 * thread de eventos do Swing, e as mensagens assíncronas do servidor voltam para o
 * {@link Listener} sempre na EDT.</p>
 */
public class ClientController {

    /**
     * Callbacks que a camada de apresentação implementa para reagir aos eventos do
     * controlador. Todos os métodos são invocados na thread de eventos do Swing.
     */
    public interface Listener {

        /** O cliente começou a tentar conectar. */
        default void onConnecting (String description) {}

        /** Conexão e login concluídos. */
        default void onConnected (String host, int chatPort, int filePort, String nickname) {}

        /** A tentativa de conexão falhou. */
        default void onConnectionFailed (String reason) {}

        /** A sessão foi encerrada, por pedido do usuário ou pelo servidor. */
        default void onDisconnected (String notice) {}

        /** Mensagem de chat recebida (sistema ou usuário). */
        default void onBroadcast (BroadcastMessage broadcast, String ownNickname) {}

        /** Lista atualizada de usuários online. */
        default void onUsers (List<String> nicknames) {}

        /** Lista atualizada de arquivos disponíveis. */
        default void onFiles (List<FileInfo> files) {}

        /** Aviso de que um arquivo novo foi enviado por outro usuário. */
        default void onNewFile (NewFileMessage file) {}

        /** Erro proveniente do servidor ou de uma operação local assíncrona. */
        default void onErrorMessage (String message) {}

        /** Uma transferência de arquivo começou. */
        default void onTransferStarted (String status) {}

        /** Uma transferência terminou (com sucesso ou com falha). */
        default void onTransferFinished (String status) {}

        /** Falha em transferência; o detalhe deve ser mostrado em um diálogo. */
        default void onTransferFailed (String title, String message) {}
    }


  
    private final ExecutorService worker = Executors.newSingleThreadExecutor(task -> {
      
        Thread thread = new Thread(task, "client-controller-worker");
      
        thread.setDaemon(true);
      
        return thread;
    });

  

    private final Listener listener;

    private ChatClient chatClient;

    private String nickname;

    private boolean connecting;

    private boolean transferring;

    private boolean closed;

  

    public ClientController (Listener listener) {
      
        if (listener == null) throw new IllegalArgumentException("O listener do controlador não pode ser nulo.");
      
        this.listener = listener;
    }

  

    public boolean isConnected () { return chatClient != null; }

    public boolean isConnecting () { return connecting; }

    public boolean isTransferring () { return transferring; }

    public String nickname () { return nickname; }


  
    /**
     * Conecta e faz o login em outra thread, pois as duas etapas bloqueiam na rede.
     * O resultado chega ao listener na EDT.
     */
    public void connect (String host, int chatPort, int filePort, String desiredNickname) {
      
      if (chatClient != null || connecting) return;

      connecting = true;
      
      listener.onConnecting("Conectando a " + host + ':' + chatPort + "...");

      worker.execute(() -> {
        
            ChatClient newClient = new ChatClient(host, chatPort, filePort);

            try {
                newClient.connect();

                String assignedNickname = newClient.login(desiredNickname);

                newClient.setMessageListener(message -> SwingUtilities.invokeLater(() -> handleServerMessage(newClient, message)));
                       
                newClient.setDisconnectListener(() -> SwingUtilities.invokeLater(() -> onConnectionLost(newClient)));

                // onConnected entra na fila antes de qualquer mensagem do servidor
              
                SwingUtilities.invokeLater(() -> onConnected(newClient, host, chatPort, filePort, assignedNickname));

                newClient.startListening();
            }
              
            catch (Exception e) {
              
                newClient.close();
              
                SwingUtilities.invokeLater(() -> onConnectionFailed(newClient, host, chatPort, filePort, e));
            }
        });
    }

  

    /**
     * Encerra a sessão de forma manual ou quando o servidor cai. O parâmetro
     * {@code notice} é opcional e, quando presente, aparece como aviso no histórico.
     */
    public void disconnect (String notice) {
        
      ChatClient current = chatClient;
      
      if (current == null) return;

      chatClient = null;
      
      nickname = null;
      
      transferring = false;

      closeConnection(current);

      listener.onDisconnected(notice);
    }

  

    /**
     * Encerra o controlador: desconecta e impede que tarefas pendentes cheguem à
     * interface depois do encerramento da janela.
     */
    public void shutdown () {
        
      closed = true;
      
      disconnect(null);
      
      worker.shutdown();
    }

  

    public void sendChatMessage (String text) {
  
      ChatClient current = chatClient;
      
      if (current == null || text == null || text.isBlank()) return;

      worker.execute(() -> {
      
        try { current.sendChatMessage(text); }
           
        catch (Exception e) {
          
            SwingUtilities.invokeLater(() -> listener.onErrorMessage("Falha ao enviar a mensagem: " + describe(e)));
          }
        }
      );
    }

  

    /**
     * Envia um arquivo. O status de andamento é informado ao listener.
     */
    public void uploadFile (Path file) {
        
      ChatClient current = chatClient;
      
      if (current == null || transferring) return;
      
      String fileName = String.valueOf(file.getFileName());
      
      beginTransfer("Enviando " + fileName + "...");
      
      runTransfer(current, "client-controller-upload", () -> {
      
        current.uploadFile(file);
        
        return "Envio concluído: " + fileName;
        
      }, "Falha no envio");
    }


  
    /**
     * Baixa um arquivo para um ".part" ao lado do destino e só o move para o nome final
     * quando o download termina. Assim, uma falha no meio do caminho preserva o arquivo
     * que existia.
     */
    public void downloadFile (FileInfo file, Path destination) {
      
      ChatClient current = chatClient;
        
      if (current == null || transferring) return;

      Path partial = destination.resolveSibling(destination.getFileName() + ".part");

      // confirma que dá para gravar antes de pedir o arquivo: se o servidor já tiver
        
      // começado a enviar os bytes, uma falha local deixaria o canal de arquivos fora
      
      // de sincronia
      
      try { Files.newOutputStream(partial).close(); }
      
      catch (IOException e) {
      
          listener.onTransferFailed("Falha ao baixar", "Falha ao gravar em " + destination.toAbsolutePath().getParent() + ". Escolha uma pasta existente com permissão de escrita.");
          
          return;
        }

        beginTransfer("Baixando " + file.name() + "...");

        runTransfer(current, "client-controller-download", () -> {
            try {
                current.downloadFile(file.name(), partial);
                Files.move(partial, destination, StandardCopyOption.REPLACE_EXISTING);
            }
            catch (Exception e) {
                try { Files.deleteIfExists(partial); }
                catch (IOException ignored) {}
                throw e;
            }
            return "Download concluído: " + destination;
        }, "Falha ao baixar");
    }

  

    /**
     * Trata uma mensagem assíncrona do servidor, sempre na thread de eventos do Swing.
     * Mensagens de uma conexão antiga (já encerrada) são descartadas.
     */
    private void handleServerMessage (ChatClient source, Message message) {
        
      if (source != chatClient || message == null) return;

      
      switch (message) {
      
        case BroadcastMessage broadcast -> listener.onBroadcast(broadcast, nickname);
        
        case UsersMessage users -> listener.onUsers(users.nicknames());
        
        case FileListMessage fileList -> listener.onFiles(fileList.files());
        
        case NewFileMessage newFile -> listener.onNewFile(newFile);
        
        case ErrorMessage error -> listener.onErrorMessage(error.message());
        
        default -> {}
        }
    }

  

    private void onConnected (ChatClient client, String host, int chatPort, int filePort, String assignedNickname) {
        
      connecting = false;

        if (closed) {
            
          closeConnection(client);
          
          return;
        }

        chatClient = client;
      
        nickname = assignedNickname;

        listener.onConnected(host, chatPort, filePort, assignedNickname);
    }

    private void onConnectionFailed (ChatClient client, String host, int chatPort, int filePort, Exception error) {
        
      connecting = false;

      // se a conexão falhou depois de já ter sido aceita, a referência precisa ser
        
      // removida para não sobrar uma conexão zumbi
      
      if (chatClient == client) {
      
        chatClient = null;
        
        nickname = null;
      }

        String reason = error instanceof ChatException? describe(error):
          
          "Falha ao conectar em " + host + " (portas " + chatPort + " e " + filePort + "): " + describe(error) + ". Confira se o servidor está em execução.";

        listener.onConnectionFailed(reason);
    }

  

    private void onConnectionLost (ChatClient source) {
  
      if (source != chatClient) return;

      disconnect(null);
      
      listener.onErrorMessage("A conexão com o servidor foi encerrada.");
    }


  
    private void beginTransfer (String status) {
  
      transferring = true;
      
      listener.onTransferStarted(status);
    }

  

    private void endTransfer (ChatClient source, String status) {
      
      if (source != chatClient) return;

      transferring = false;
      
      listener.onTransferFinished(status);
    }

  

    private void failTransfer (ChatClient source, String title, Exception error) {
  
      if (source != chatClient) return;

      endTransfer(source, title + '.');
    
      listener.onTransferFailed(title, describe(error));
    }

  

    private void runTransfer (ChatClient current, String threadName, Callable<String> transfer, String failureTitle) {


      
      Thread thread = new Thread(() -> {
      
        try {
        
          String result = transfer.call();
          
          SwingUtilities.invokeLater(() -> endTransfer(current, result));
          
        }
        
        catch (Exception e) {
        
          SwingUtilities.invokeLater(() -> failTransfer(current, failureTitle, e));
          
        }
        
      }, threadName);

      
      
      thread.setDaemon(true);
      
      thread.start();
    }

  

    /**
     * Envia o logout em outra thread e espera no máximo 2 segundos, para a janela
     * continuar respondendo mesmo que o servidor esteja travado.
     */
    private void closeConnection (ChatClient current) {
        
      Thread thread = new Thread(current::logout, "client-controller-logout");
      
      thread.setDaemon(true);
      
      thread.start();

       
      try { thread.join(2000); }
        
      catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

  

    private String describe (Exception error) {
        
      String message = error.getMessage();
      
      return message != null && !message.isBlank() ? message : error.getClass().getSimpleName();
    }
}
