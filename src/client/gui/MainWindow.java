package client.gui;

import client.ChatClient;
import common.exception.ChatException;
import common.model.FileInfo;
import common.protocol.messageCommon.ErrorMessage;
import common.protocol.messageCommon.Message;
import common.protocol.serverClientMessages.BroadcastMessage;
import common.protocol.serverClientMessages.FileListMessage;
import common.protocol.serverClientMessages.NewFileMessage;
import common.protocol.serverClientMessages.UsersMessage;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

/**
 * Janela principal do cliente: reúne o chat, a lista de usuários online e a lista de
 * arquivos do servidor. Toda a comunicação passa pelo {@link ChatClient}. As chamadas que
 * podem bloquear (conectar, enviar mensagem, enviar e baixar arquivo) rodam fora da thread
 * de eventos do Swing, e as mensagens assíncronas do servidor voltam para ela por
 * {@link SwingUtilities#invokeLater(Runnable)}.
 */
public class MainWindow extends JFrame {

    private static final String WINDOW_TITLE = "Chat e Arquivos TCP";

    private static final String DEFAULT_HOST = "localhost";

    private static final int DEFAULT_CHAT_PORT = 12345;

    private static final int DEFAULT_FILE_PORT = 12346;

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss");

    private static final AttributeSet TEXT_STYLE = new SimpleAttributeSet();

    private static final AttributeSet TIME_STYLE = newStyle(Color.GRAY, false, false);

    private static final AttributeSet OWN_STYLE = newStyle(new Color(25, 100, 190), true, false);

    private static final AttributeSet OTHER_STYLE = newStyle(new Color(30, 125, 65), true, false);

    private static final AttributeSet SYSTEM_STYLE = newStyle(Color.GRAY, false, true);

    private static final AttributeSet ERROR_STYLE = newStyle(new Color(190, 40, 40), false, true);
    
    private static final ChatPanel CHAT_PANEL = new ChatPanel();

    private final JTextPane CHAT_LOG = new JTextPane();

    private final JTextField CHAT_INPUT = new JTextField();

    private final JButton SEND_BUTTON = new JButton("Enviar");

    private final DefaultListModel<String> USERS_MODEL = new DefaultListModel<>();

    private final JPanel USERS_PANEL = new JPanel(new BorderLayout());

    private final DefaultTableModel FILES_MODEL = new DefaultTableModel(new String[] { "Nome", "Tamanho", "Autor", "Enviado em" }, 0);

    private final JTable FILES_TABLE = new JTable(FILES_MODEL);

    private final JPanel FILES_PANEL = new JPanel(new BorderLayout(0, 6));

    private final JButton UPLOAD_BUTTON = new JButton("Enviar arquivo...");

    private final JButton DOWNLOAD_BUTTON = new JButton("Baixar selecionado...");

    private final JLabel STATUS_LABEL = new JLabel();

    private final JProgressBar ACTIVITY_BAR = new JProgressBar();

    private final JMenuItem CONNECT_ITEM = new JMenuItem("Conectar...");

    private final JMenuItem DISCONNECT_ITEM = new JMenuItem("Desconectar");

    private final List<FileInfo> FILES = new ArrayList<>();

    private final ExecutorService CHAT_WORKER = newWorker("gui-chat-worker");

    private ChatClient chatClient;

    private String nickname;

    private boolean connecting;

    private boolean transferring;

    private String lastHost = DEFAULT_HOST;

    private int lastChatPort = DEFAULT_CHAT_PORT;

    private int lastFilePort = DEFAULT_FILE_PORT;

    private String lastNickname = System.getProperty("user.name", "");



    public MainWindow () {

        super(WINDOW_TITLE);

        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);

        setMinimumSize(new Dimension(760, 520));

        setSize(980, 700);

        setLocationRelativeTo(null);

        setJMenuBar(buildMenuBar());

        add(buildContent(), BorderLayout.CENTER);

        add(buildStatusBar(), BorderLayout.SOUTH);

        addWindowListener(new WindowAdapter() {

            @Override public void windowClosing (WindowEvent event) { exit(); }
        });

        setStatus("Desconectado. Use Conexão > Conectar para entrar no chat.");

        refreshControls();
    }



    /**
     * Abre a janela do cliente e pede os dados da conexão.
     */
    public static void main (String[] args) {

        SwingUtilities.invokeLater(() -> {

            try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); }

            catch (Exception e) { System.err.println("Falha ao aplicar o visual do sistema: " + e.getMessage()); }

            MainWindow window = new MainWindow();

            window.setVisible(true);

            window.askAndConnect();
        });
    }



    private JMenuBar buildMenuBar () {

        CONNECT_ITEM.addActionListener(event -> askAndConnect());

        DISCONNECT_ITEM.addActionListener(event -> requestDisconnect());

        JMenuItem exitItem = new JMenuItem("Sair");

        exitItem.addActionListener(event -> exit());

        JMenu connectionMenu = new JMenu("Conexão");

        connectionMenu.add(CONNECT_ITEM);

        connectionMenu.add(DISCONNECT_ITEM);

        connectionMenu.addSeparator();

        connectionMenu.add(exitItem);

        JMenuBar menuBar = new JMenuBar();

        menuBar.add(connectionMenu);

        return menuBar;
    }



    private JPanel buildContent () {

        JPanel content = new JPanel(new BorderLayout(8, 8));

        content.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        content.add(buildChatPanel(), BorderLayout.CENTER);

        content.add(buildUsersPanel(), BorderLayout.EAST);

        content.add(buildFilesPanel(), BorderLayout.SOUTH);

        return content;
    }



    private JPanel buildChatPanel () {

        CHAT_LOG.setEditable(false);

        CHAT_INPUT.addActionListener(event -> sendChatMessage());

        SEND_BUTTON.addActionListener(event -> sendChatMessage());

        JPanel inputRow = new JPanel(new BorderLayout(6, 0));

        inputRow.add(CHAT_INPUT, BorderLayout.CENTER);

        inputRow.add(SEND_BUTTON, BorderLayout.EAST);

        JPanel panel = new JPanel(new BorderLayout(0, 6));

        panel.setBorder(titledBorder("Chat"));

        panel.add(new JScrollPane(CHAT_LOG), BorderLayout.CENTER);

        panel.add(inputRow, BorderLayout.SOUTH);

        return panel;
    }



    private JPanel buildUsersPanel () {

        USERS_PANEL.setBorder(titledBorder("Usuários online"));

        USERS_PANEL.setPreferredSize(new Dimension(220, 0));

        USERS_PANEL.add(new JScrollPane(new JList<>(USERS_MODEL)), BorderLayout.CENTER);

        return USERS_PANEL;
    }



    private JPanel buildFilesPanel () {

        FILES_TABLE.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        FILES_TABLE.setFillsViewportHeight(true);

        FILES_TABLE.setRowHeight(22);

        FILES_TABLE.getTableHeader().setReorderingAllowed(false);

//      sem editor padrão, as células ficam somente para leitura

        FILES_TABLE.setDefaultEditor(Object.class, null);

        FILES_TABLE.getColumnModel().getColumn(0).setPreferredWidth(420);

        FILES_TABLE.getColumnModel().getColumn(1).setPreferredWidth(90);

        FILES_TABLE.getColumnModel().getColumn(2).setPreferredWidth(160);

        FILES_TABLE.getColumnModel().getColumn(3).setPreferredWidth(140);

        DefaultTableCellRenderer rightAligned = new DefaultTableCellRenderer();

        rightAligned.setHorizontalAlignment(SwingConstants.RIGHT);

        FILES_TABLE.getColumnModel().getColumn(1).setCellRenderer(rightAligned);

        FILES_TABLE.getSelectionModel().addListSelectionListener(event -> refreshControls());

        FILES_TABLE.addMouseListener(new MouseAdapter() {

            @Override public void mouseClicked (MouseEvent event) {

                if (event.getClickCount() == 2) downloadSelectedFile();
            }
        });

        UPLOAD_BUTTON.addActionListener(event -> chooseAndUploadFile());

        DOWNLOAD_BUTTON.addActionListener(event -> downloadSelectedFile());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));

        buttons.add(UPLOAD_BUTTON);

        buttons.add(DOWNLOAD_BUTTON);

        FILES_PANEL.setBorder(titledBorder("Arquivos no servidor"));

        FILES_PANEL.setPreferredSize(new Dimension(0, 240));

        FILES_PANEL.add(new JScrollPane(FILES_TABLE), BorderLayout.CENTER);

        FILES_PANEL.add(buttons, BorderLayout.SOUTH);

        return FILES_PANEL;
    }



    private JPanel buildStatusBar () {

        ACTIVITY_BAR.setIndeterminate(true);

        ACTIVITY_BAR.setVisible(false);

        ACTIVITY_BAR.setPreferredSize(new Dimension(160, 14));

        JPanel statusBar = new JPanel(new BorderLayout(8, 0));

        statusBar.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Color.LIGHT_GRAY), BorderFactory.createEmptyBorder(5, 10, 5, 10)));

        statusBar.add(STATUS_LABEL, BorderLayout.CENTER);

        statusBar.add(ACTIVITY_BAR, BorderLayout.EAST);

        return statusBar;
    }



    private void askAndConnect () {

        if (chatClient != null || connecting) return;

        ConnectionData data = askConnectionData();

        if (data == null) return;

        lastHost = data.host();

        lastChatPort = data.chatPort();

        lastFilePort = data.filePort();

        lastNickname = data.nickname();

        connect(data);
    }



    private ConnectionData askConnectionData () {

        JTextField hostField = new JTextField(lastHost, 18);

        JTextField chatPortField = new JTextField(String.valueOf(lastChatPort), 18);

        JTextField filePortField = new JTextField(String.valueOf(lastFilePort), 18);

        JTextField nicknameField = new JTextField(lastNickname, 18);

        JPanel form = new JPanel(new GridLayout(0, 2, 8, 8));

        form.add(new JLabel("Servidor:"));

        form.add(hostField);

        form.add(new JLabel("Porta de resenha:"));

        form.add(chatPortField);

        form.add(new JLabel("Porta de arquivos:"));

        form.add(filePortField);

        form.add(new JLabel("Apelido:"));

        form.add(nicknameField);

        while (true) {

            JOptionPane pane = new JOptionPane(form, JOptionPane.PLAIN_MESSAGE, JOptionPane.OK_CANCEL_OPTION);

            JDialog dialog = pane.createDialog(this, "Conectar ao servidor");

            dialog.addWindowFocusListener(new WindowAdapter() {

                @Override public void windowGainedFocus (WindowEvent event) {

                    nicknameField.requestFocusInWindow();

                    dialog.removeWindowFocusListener(this);
                }
            });

            dialog.setVisible(true);

            dialog.dispose();

            if (!(pane.getValue() instanceof Integer option) || option != JOptionPane.OK_OPTION) return null;

            try {

                String host = hostField.getText().trim();

                String desiredNickname = nicknameField.getText().trim();

                if (host.isEmpty()) throw new IllegalArgumentException("Informe o endereço do servidor.");

                int chatPort = parsePort(chatPortField.getText(), "do chat");

                int filePort = parsePort(filePortField.getText(), "de arquivos");

                if (desiredNickname.isEmpty()) throw new IllegalArgumentException("Informe o seu apelido.");

                return new ConnectionData(host, chatPort, filePort, desiredNickname);
            }

            catch (IllegalArgumentException e) { showMessage(e.getMessage(), "Dados da conexão", JOptionPane.WARNING_MESSAGE); }
        }
    }



    private int parsePort (String text, String name) {

        try {

            int port = Integer.parseInt(text.trim());

            if (port >= 1 && port <= 65535) return port;
        }

        catch (NumberFormatException ignored) {}

        throw new IllegalArgumentException("Informe a porta " + name + " com um número entre 1 e 65535.");
    }



    private void onConnectionLost (ChatClient source) {

        if (source != chatClient) return;

        disconnect(null);

        CHAT_PANEL.showError("A conexão com o servidor foi encerrada.");
    }



    /**
     * Conecta e faz o login em outra thread, pois as duas etapas bloqueiam na rede.
     * O resultado volta para a thread de eventos do Swing.
     */
    private void connect (ConnectionData data) {

        connecting = true;

        ACTIVITY_BAR.setVisible(true);

        setStatus("Conectando a " + data.host() + ':' + data.chatPort() + "...");

        refreshControls();

        CHAT_WORKER.execute(() -> {

            ChatClient newClient = new ChatClient(data.host(), data.chatPort(), data.filePort());

            try {

                newClient.connect();

                String assignedNickname = newClient.login(data.nickname());

                newClient.setMessageListener(message -> SwingUtilities.invokeLater(() -> handleServerMessage(newClient, message)));

                newClient.setDisconnectListener(() -> SwingUtilities.invokeLater(() -> onConnectionLost(newClient)));

//              onConnected entra na fila antes de qualquer mensagem do servidor

                SwingUtilities.invokeLater(() -> onConnected(newClient, data, assignedNickname));

                newClient.startListening();
            }

            catch (Exception e) {

                newClient.close();

                SwingUtilities.invokeLater(() -> onConnectionFailed(data, e));
            }
        });
    }



    private void onConnected (ChatClient connectedClient, ConnectionData data, String assignedNickname) {

        connecting = false;

        ACTIVITY_BAR.setVisible(false);

        if (!isDisplayable()) {

            closeConnection(connectedClient);

            return;
        }

        chatClient = connectedClient;

        nickname = assignedNickname;

        setTitle(WINDOW_TITLE + " - " + nickname);

        setStatus("Conectado a " + data.host() + " (resenha " + data.chatPort() + ", arquivos " + data.filePort() + ") como " + nickname + '.');

        if (!assignedNickname.equals(data.nickname()))

            appendNotice(System.currentTimeMillis(), "O apelido " + data.nickname() + " já estava em uso. Você entrou como " + assignedNickname + '.', SYSTEM_STYLE);

        refreshControls();

        CHAT_INPUT.requestFocusInWindow();
    }



    private void onConnectionFailed (ConnectionData data, Exception error) {

        connecting = false;

        ACTIVITY_BAR.setVisible(false);

        setStatus("Desconectado. Use Conexão > Conectar para entrar na conversa.");

        refreshControls();

        String reason = error instanceof ChatException?

                describe(error) :

                "Falha ao conectar em " + data.host() + " (portas " + data.chatPort() + " e " + data.filePort() + "): " + describe(error) + ". Confira se o servidor está em execução.";

        showMessage(reason, "Falha na conexão", JOptionPane.ERROR_MESSAGE);
    }



    private void requestDisconnect () {

        if (transferring && !confirm("Há uma transferência em andamento. Deseja desconectar mesmo assim?", "Desconectar")) return;

        disconnect("Você saiu da conversa.");
    }



    private void disconnect (String notice) {

        ChatClient current = chatClient;

        if (current == null) return;

        chatClient = null;

        nickname = null;

        transferring = false;

        ACTIVITY_BAR.setVisible(false);

        closeConnection(current);

        USERS_MODEL.clear();

        USERS_PANEL.setBorder(titledBorder("Usuários online"));

        FILES.clear();

        FILES_MODEL.setRowCount(0);

        FILES_PANEL.setBorder(titledBorder("Arquivos no servidor"));

        setTitle(WINDOW_TITLE);

        setStatus("Desconectado. Use Conexão > Conectar para entrar na conversa.");

        if (notice != null) appendNotice(System.currentTimeMillis(), notice, SYSTEM_STYLE);

        refreshControls();
    }



    /**
     * Envia o logout em outra thread e espera no máximo 2 segundos, para a janela
     * continuar respondendo mesmo que o servidor esteja travado.
     */
    private void closeConnection (ChatClient current) {

        Thread thread = new Thread(current::logout, "gui-logout");

        thread.setDaemon(true);

        thread.start();

        try { thread.join(2000); }

        catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }



    private void exit () {

        if (transferring && !confirm("Há uma transferência em andamento. Deseja sair mesmo assim?", "Sair")) return;

        disconnect(null);

        CHAT_WORKER.shutdown();

        dispose();
    }



    private void sendChatMessage () {

        ChatClient current = chatClient;

        String text = CHAT_INPUT.getText().trim();

        if (current == null || text.isEmpty()) return;

        CHAT_INPUT.setText("");

        CHAT_WORKER.execute(() -> {

            try { current.sendChatMessage(text); }

            catch (Exception e) {

                SwingUtilities.invokeLater(() -> appendNotice(System.currentTimeMillis(), "Falha ao enviar a mensagem: " + describe(e), ERROR_STYLE));
            }
        });
    }



    /**
     * Trata uma mensagem assíncrona do servidor, sempre na thread de eventos do Swing.
     * Mensagens de uma conexão antiga (já encerrada) são descartadas.
     */
    private void handleServerMessage (ChatClient source, Message message) {

        if (source != chatClient || message == null) return;

        switch (message) {

            case BroadcastMessage broadcast -> showBroadcast(broadcast);

            case UsersMessage users -> showUsers(users.nicknames());

            case FileListMessage fileList -> showFiles(fileList.files());

            case NewFileMessage newFile -> appendNotice(System.currentTimeMillis(), newFile.authorNickname() + " enviou o arquivo " + newFile.fileName() + " (" + formatSize(newFile.fileSize()) + ").", SYSTEM_STYLE);

            case ErrorMessage error -> appendNotice(System.currentTimeMillis(), "Erro do servidor: " + error.message(), ERROR_STYLE);

            default -> {}
        }
    }



    private void showBroadcast (BroadcastMessage broadcast) {

        if (broadcast.systemMessage()) {

            appendNotice(broadcast.timestamp(), broadcast.text(), SYSTEM_STYLE);

            return;
        }

        append('[' + formatTime(broadcast.timestamp()) + ']' + ' ', TIME_STYLE);

        append(broadcast.sender() + ": ", broadcast.sender().equals(nickname)? OWN_STYLE : OTHER_STYLE);

        append(broadcast.text() + "\n", TEXT_STYLE);

        scrollToEnd();
    }



    private void showUsers (List<String> nicknames) {

        List<String> sorted = new ArrayList<>(nicknames);

        sorted.sort(String.CASE_INSENSITIVE_ORDER);

        USERS_MODEL.clear();

        for (String user : sorted) USERS_MODEL.addElement(user.equals(nickname)? user + " (você)" : user);

        USERS_PANEL.setBorder(titledBorder("Usuários online (" + sorted.size() + ')'));
    }



    private void showFiles (List<FileInfo> files) {

        FileInfo previouslySelected = selectedFile();

        FILES.clear();

        FILES.addAll(files);

        FILES.sort(Comparator.comparingLong(FileInfo::uploadTimestampMillis).reversed());

        FILES_MODEL.setRowCount(0);

        for (FileInfo file : FILES)

            FILES_MODEL.addRow(new Object[] { file.name(), formatSize(file.fileSize()), file.authorNickname(), file.formattedUploadTime() });

//      mantém o arquivo que o usuário tinha selecionado, mesmo com a lista reordenada

        if (previouslySelected != null) {

            for (int row = 0; row < FILES.size(); row++) {

                if (FILES.get(row).name().equals(previouslySelected.name())) FILES_TABLE.setRowSelectionInterval(row, row);
            }
        }

        FILES_PANEL.setBorder(titledBorder("Arquivos no servidor (" + FILES.size() + ')'));

        refreshControls();
    }



    private void chooseAndUploadFile () {

        if (chatClient == null || transferring) return;

        JFileChooser chooser = new JFileChooser();

        chooser.setDialogTitle("Escolha o arquivo para enviar");

        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;

        uploadFile(chooser.getSelectedFile().toPath());
    }



    private void uploadFile (Path file) {

        ChatClient current = chatClient;

        if (current == null || transferring) return;

        String fileName = String.valueOf(file.getFileName());

        beginTransfer("Enviando " + fileName + "...");

        runTransfer(current, "gui-upload", "Falha no envio", () -> {

            current.uploadFile(file);

            return "Envio concluído: " + fileName;
        });
    }



    private void downloadSelectedFile () {

        if (chatClient == null || transferring) return;

        FileInfo selected = selectedFile();

        if (selected == null) {

            showMessage("Selecione um arquivo da lista para baixar.", "Download", JOptionPane.INFORMATION_MESSAGE);

            return;
        }

        JFileChooser chooser = new JFileChooser();

        chooser.setDialogTitle("Salvar arquivo como");

        chooser.setSelectedFile(new File(selected.name()));

        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;

        Path destination;

        try { destination = chooser.getSelectedFile().toPath(); }

        catch (InvalidPathException e) {

            showMessage("O nome escolhido é inválido neste sistema: " + describe(e), "Download", JOptionPane.ERROR_MESSAGE);

            return;
        }

        if (Files.exists(destination) && !confirm("O arquivo " + destination.getFileName() + " já existe. Deseja substituí-lo?", "Confirmar substituição")) return;

        downloadFile(selected, destination);
    }



    /**
     * Baixa para um arquivo ".part" ao lado do destino e só o move para o nome final quando
     * o download termina. Assim, uma falha no meio do caminho preserva o arquivo que existia.
     */
    private void downloadFile (FileInfo file, Path destination) {

        ChatClient current = chatClient;

        if (current == null || transferring) return;

        Path partial = destination.resolveSibling(destination.getFileName() + ".part");

//      confirma que dá para gravar antes de pedir o arquivo: se o servidor já tiver
        
//      começado a enviar os bytes, uma falha local deixaria o canal de arquivos fora de sincronia

        try { Files.newOutputStream(partial).close(); }

        catch (IOException e) {

            showMessage("Falha ao gravar em " + destination.toAbsolutePath().getParent() + ". Escolha uma pasta existente com permissão de escrita.", "Download", JOptionPane.ERROR_MESSAGE);

            return;
        }

        beginTransfer("Baixando " + file.name() + " (" + formatSize(file.fileSize()) + ")...");

        runTransfer(current, "gui-download", "Falha ao baixar", () -> {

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
        });
    }



    private void runTransfer (ChatClient current, String threadName, String failureTitle, Callable<String> transfer) {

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



    private void beginTransfer (String status) {

        transferring = true;

        ACTIVITY_BAR.setVisible(true);

        setStatus(status);

        refreshControls();
    }



    private void endTransfer (ChatClient source, String status) {

        if (source != chatClient) return;

        transferring = false;

        ACTIVITY_BAR.setVisible(false);

        setStatus(status);

        refreshControls();
    }



    private void failTransfer (ChatClient source, String title, Exception error) {

        if (source != chatClient) return;

        endTransfer(source, title + '.');

        showMessage(describe(error), title, JOptionPane.ERROR_MESSAGE);
    }



    private void refreshControls () {

        boolean online = chatClient != null;

        boolean idle = online && !transferring;

        CHAT_INPUT.setEnabled(online);

        SEND_BUTTON.setEnabled(online);

        UPLOAD_BUTTON.setEnabled(idle);

        DOWNLOAD_BUTTON.setEnabled(idle && selectedFile() != null);

        CONNECT_ITEM.setEnabled(!online && !connecting);

        DISCONNECT_ITEM.setEnabled(online);
    }



    private void setStatus (String text) { STATUS_LABEL.setText(text); }

    private FileInfo selectedFile () {

        int row = FILES_TABLE.getSelectedRow();

        return row >= 0 && row < FILES.size()? FILES.get(row) : null;
    }



    private void append (String text, AttributeSet style) {

        StyledDocument document = CHAT_LOG.getStyledDocument();

        try { document.insertString(document.getLength(), text, style); }

        catch (BadLocationException e) { throw new IllegalStateException("Posição inválida no histórico de conversa.", e); }
    }



    private void appendNotice (long timestamp, String text, AttributeSet style) {

        append('[' + formatTime(timestamp) + ']' + ' ', TIME_STYLE);

        append(text + '\n', style);

        scrollToEnd();
    }



    private void scrollToEnd () { CHAT_LOG.setCaretPosition(CHAT_LOG.getDocument().getLength()); }

    private String formatTime (long timestamp) {

        return LocalDateTime.ofInstant(Instant.ofEpochMilli(timestamp), ZoneId.systemDefault()).format(TIME_FORMATTER);
    }



    private String formatSize (long bytes) {

        if (bytes < 1024) return bytes + " B";

        String[] units = { "KB", "MB", "GB", "TB" };

        double value = bytes / 1024.0;

        int unit = 0;

        while (value >= 1024 && unit < units.length - 1) {

            value /= 1024;

            unit++;
        }

        return String.format("%.1f %s", value, units[unit]);
    }



    private String describe (Exception error) {

        String message = error.getMessage();

        return message != null && !message.isBlank()? message : error.getClass().getSimpleName();
    }



    private boolean confirm (String question, String title) {

        return JOptionPane.showConfirmDialog(this, question, title, JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE) == JOptionPane.YES_OPTION;
    }



    private void showMessage (String message, String title, int messageType) { JOptionPane.showMessageDialog(this, message, title, messageType); }



    private static AttributeSet newStyle (Color color, boolean bold, boolean italic) {

        SimpleAttributeSet style = new SimpleAttributeSet();

        StyleConstants.setForeground(style, color);

        StyleConstants.setBold(style, bold);

        StyleConstants.setItalic(style, italic);

        return style;
    }



    private static Border titledBorder (String title) {

        return BorderFactory.createCompoundBorder(BorderFactory.createTitledBorder(title), BorderFactory.createEmptyBorder(2, 6, 6, 6));
    }



    private static ExecutorService newWorker (String name) {

        return Executors.newSingleThreadExecutor(task -> {

            Thread thread = new Thread(task, name);

            thread.setDaemon(true);

            return thread;
        });
    }
}