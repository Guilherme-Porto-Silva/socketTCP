package client.gui;

import common.model.FileInfo;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

/**
 * Painel dos arquivos do servidor: tabela com nome, tamanho, autor e data de envio (o mais novo
 * primeiro) e os botões para enviar e baixar. O painel cuida só da tela: abre as janelas de escolha
 * de arquivo e entrega o resultado aos listeners de {@link #setUploadListener(Consumer)} e
 * {@link #setDownloadListener(BiConsumer)}. A lista chega por {@link #setFiles(List)}. Todos os
 * métodos devem rodar na thread de eventos do Swing.
 */
public class FilesPanel extends JPanel {

    private final DefaultTableModel FILES_MODEL = new DefaultTableModel(new String[] { "Nome", "Tamanho", "Autor", "Enviado em" }, 0);

    private final JTable FILES_TABLE = new JTable(FILES_MODEL);

    private final JButton UPLOAD_BUTTON = new JButton("Enviar arquivo...");

    private final JButton DOWNLOAD_BUTTON = new JButton("Baixar selecionado...");

    private final List<FileInfo> FILES = new ArrayList<>();

    private boolean transferEnabled = true;

    private Consumer<Path> uploadListener;

    private BiConsumer<FileInfo, Path> downloadListener;



    public FilesPanel () {

        super(new BorderLayout(0, 6));

        setBorder(titledBorder("Arquivos no servidor"));

        setPreferredSize(new Dimension(0, 240));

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

        FILES_TABLE.getSelectionModel().addListSelectionListener(event -> refreshButtons());

//      dois cliques sobre uma linha pedem o download daquele arquivo

        FILES_TABLE.addMouseListener(new MouseAdapter() {

            @Override public void mouseClicked (MouseEvent event) {

                if (event.getClickCount() == 2 && FILES_TABLE.rowAtPoint(event.getPoint()) >= 0) chooseAndDownload();
            }
        });

        UPLOAD_BUTTON.addActionListener(event -> chooseAndUpload());

        DOWNLOAD_BUTTON.addActionListener(event -> chooseAndDownload());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));

        buttons.add(UPLOAD_BUTTON);

        buttons.add(DOWNLOAD_BUTTON);

        add(new JScrollPane(FILES_TABLE), BorderLayout.CENTER);

        add(buttons, BorderLayout.SOUTH);

        refreshButtons();
    }



    /**
     * Registra quem recebe o arquivo escolhido para envio (caminho de um arquivo existente).
     */
    public void setUploadListener (Consumer<Path> listener) { uploadListener = listener; }

    /**
     * Registra quem recebe o arquivo do servidor escolhido para baixar e o caminho de destino
     * que o usuário confirmou (a substituição de um arquivo existente já foi autorizada).
     */
    public void setDownloadListener (BiConsumer<FileInfo, Path> listener) { downloadListener = listener; }



    /**
     * Habilita ou desabilita o envio e o download (por exemplo, durante outra transferência).
     * A lista continua visível e selecionável nos dois casos.
     */
    public void setTransferEnabled (boolean enabled) {

        transferEnabled = enabled;

        refreshButtons();
    }



    /**
     * Troca a lista exibida. O mais novo aparece primeiro e o arquivo que estava selecionado
     * continua selecionado quando ainda existe na lista nova.
     */
    public void setFiles (List<FileInfo> files) {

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

        setBorder(titledBorder("Arquivos no servidor (" + FILES.size() + ")"));

        refreshButtons();
    }



    /**
     * Esvazia a lista (por exemplo, depois de desconectar).
     */
    public void clearFiles () {

        FILES.clear();

        FILES_MODEL.setRowCount(0);

        setBorder(titledBorder("Arquivos no servidor"));

        refreshButtons();
    }



    /**
     * Formata uma quantidade de bytes para leitura humana (B, KB, MB, GB ou TB), com uma casa decimal.
     */
    public static String formatSize (long bytes) {

        if (bytes < 1024) return bytes + " B";

        String[] units = { "KB", "MB", "GB", "TB" };

        double value = bytes / 1024.0;

        int unit = 0;

//      compara já arredondado: 1023,99 KB aparece como "1,0 MB" e não como "1024,0 KB"

        while (Math.round(value * 10) >= 10240 && unit < units.length - 1) {

            value /= 1024;

            unit++;
        }

        return String.format("%.1f %s", value, units[unit]);
    }



    private void chooseAndUpload () {

        if (!transferEnabled || uploadListener == null) return;

        JFileChooser chooser = new JFileChooser();

        chooser.setDialogTitle("Escolha o arquivo para enviar");

        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;

        uploadListener.accept(chooser.getSelectedFile().toPath());
    }



    private void chooseAndDownload () {

        FileInfo selected = selectedFile();

        if (!transferEnabled || downloadListener == null || selected == null) return;

        JFileChooser chooser = new JFileChooser();

        chooser.setDialogTitle("Salvar arquivo como");

        chooser.setSelectedFile(new File(selected.name()));

        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;

        Path destination;

        try { destination = chooser.getSelectedFile().toPath(); }

        catch (InvalidPathException e) {

            JOptionPane.showMessageDialog(this, "O nome escolhido é inválido neste sistema: " + e.getMessage(), "Download", JOptionPane.ERROR_MESSAGE);

            return;
        }

        if (Files.exists(destination) && !confirm("O arquivo " + destination.getFileName() + " já existe. Deseja substituí-lo?", "Confirmar substituição")) return;

        downloadListener.accept(selected, destination);
    }



    private void refreshButtons () {

        UPLOAD_BUTTON.setEnabled(transferEnabled);

        DOWNLOAD_BUTTON.setEnabled(transferEnabled && selectedFile() != null);
    }



    private FileInfo selectedFile () {

        int row = FILES_TABLE.getSelectedRow();

        return row >= 0 && row < FILES.size()? FILES.get(row) : null;
    }



    private boolean confirm (String question, String title) {

        return JOptionPane.showConfirmDialog(this, question, title, JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE) == JOptionPane.YES_OPTION;
    }



    private static Border titledBorder (String title) {

        return BorderFactory.createCompoundBorder(BorderFactory.createTitledBorder(title), BorderFactory.createEmptyBorder(2, 6, 6, 6));
    }
}