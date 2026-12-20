import javax.swing.*;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.nio.file.Files;
import java.security.KeyPair;
import java.security.PrivateKey;
import java.security.PublicKey;

public class WhosfessGUI extends JFrame {
    // Palet soft cream & muted slate
    private static final Color BG_CREAM = new Color(247, 244, 237);
    private static final Color CARD_BG = new Color(255, 253, 249);
    private static final Color FIELD_BG = new Color(250, 248, 244);
    private static final Color SLATE_DARK = new Color(51, 65, 85);
    private static final Color SLATE_HOVER = new Color(30, 41, 59);
    private static final Color SLATE_MUTED = new Color(100, 116, 139);
    private static final Color BORDER_SOFT = new Color(226, 220, 210);
    private static final Color STATUS_OK = new Color(22, 101, 52);
    private static final Color STATUS_ERR = new Color(185, 28, 28);

    private ReplayGuard replayGuard;

    public WhosfessGUI() {
        setTitle("WhoSfess");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(720, 560);
        setMinimumSize(new Dimension(640, 500));
        setLocationRelativeTo(null);
        getContentPane().setBackground(BG_CREAM);

        try {
            replayGuard = new ReplayGuard("used_nonces.txt");
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Gagal menyiapkan riwayat pesan: " + e.getMessage());
        }

        // Header minimalis
        JPanel header = new JPanel(new BorderLayout(0, 4));
        header.setBackground(BG_CREAM);
        header.setBorder(new EmptyBorder(22, 28, 12, 28));

        JLabel title = new JLabel("WhoSfess");
        title.setFont(new Font("SansSerif", Font.BOLD, 26));
        title.setForeground(SLATE_DARK);

        JLabel subtitle = new JLabel("Ruang kirim & baca pesan anonim dengan aman");
        subtitle.setFont(new Font("SansSerif", Font.PLAIN, 13));
        subtitle.setForeground(SLATE_MUTED);

        header.add(title, BorderLayout.NORTH);
        header.add(subtitle, BorderLayout.SOUTH);

        // Tabs lebih bersih
        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(new Font("SansSerif", Font.BOLD, 13));
        tabs.setBackground(BG_CREAM);
        tabs.setForeground(SLATE_DARK);
        tabs.setBorder(new EmptyBorder(0, 24, 20, 24));

        tabs.addTab("  Kirim Pesan  ", buildSenderPanel());
        tabs.addTab("  Baca Pesan  ", buildAdminPanel());
        tabs.addTab("  Pengaturan Kunci  ", buildKeySetupPanel());

        setLayout(new BorderLayout());
        add(header, BorderLayout.NORTH);
        add(tabs, BorderLayout.CENTER);
    }

    private JPanel buildSenderPanel() {
        JPanel outer = createCardPanel();

        // Baris kunci penerima
        JTextField pubKeyField = createStyledTextField("keys/admin_public.pem");
        JButton browseKeyBtn = createSecondaryButton("Pilih...");
        browseKeyBtn.addActionListener(e -> chooseFile(pubKeyField, false));

        JPanel keyRow = new JPanel(new BorderLayout(10, 0));
        keyRow.setOpaque(false);
        keyRow.add(createLabel("Kunci Penerima"), BorderLayout.WEST);
        keyRow.add(pubKeyField, BorderLayout.CENTER);
        keyRow.add(browseKeyBtn, BorderLayout.EAST);

        // Area pesan
        JTextArea messageArea = new JTextArea(7, 40);
        messageArea.setLineWrap(true);
        messageArea.setWrapStyleWord(true);
        messageArea.setFont(new Font("SansSerif", Font.PLAIN, 14));
        messageArea.setForeground(SLATE_DARK);
        messageArea.setBackground(FIELD_BG);
        messageArea.setBorder(new EmptyBorder(10, 12, 10, 12));

        JScrollPane msgScroll = new JScrollPane(messageArea);
        msgScroll.setBorder(new LineBorder(BORDER_SOFT, 1, true));

        // Area resi anonim + tombol salin
        JTextField receiptField = createStyledTextField("");
        receiptField.setEditable(false);
        receiptField.setFont(new Font("Monospaced", Font.PLAIN, 12));
        receiptField.setForeground(SLATE_MUTED);

        JButton copyBtn = createSecondaryButton("Salin Resi");
        copyBtn.addActionListener(e -> {
            String text = receiptField.getText().trim();
            if (!text.isEmpty()) {
                Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);
                JOptionPane.showMessageDialog(this, "Kode resi berhasil disalin.");
            }
        });

        JPanel receiptRow = new JPanel(new BorderLayout(10, 0));
        receiptRow.setOpaque(false);
        receiptRow.add(receiptField, BorderLayout.CENTER);
        receiptRow.add(copyBtn, BorderLayout.EAST);

        JPanel receiptBlock = new JPanel(new BorderLayout(0, 6));
        receiptBlock.setOpaque(false);
        receiptBlock.add(createLabel("Kode Resi Anonim (simpan sebagai bukti kirim)"), BorderLayout.NORTH);
        receiptBlock.add(receiptRow, BorderLayout.CENTER);

        // Tombol utama
        JButton sendBtn = createPrimaryButton("Kunci & Simpan Pesan (.menfess)");
        sendBtn.addActionListener(e -> {
            String msg = messageArea.getText().trim();
            if (msg.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Tulis pesan terlebih dahulu.", "Pesan Kosong", JOptionPane.WARNING_MESSAGE);
                return;
            }
            try {
                PublicKey pubKey = KeyManager.loadPublicKey(pubKeyField.getText().trim());
                CryptoService.MenfessPacket packet = CryptoService.encryptMessage(msg, pubKey);

                JFileChooser chooser = new JFileChooser();
                chooser.setSelectedFile(new File("pesan.menfess"));
                if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
                    Files.writeString(chooser.getSelectedFile().toPath(), packet.serialize());
                    receiptField.setText(packet.receiptHash);
                    JOptionPane.showMessageDialog(this, "Pesan aman berhasil disimpan ke:\n" +
                            chooser.getSelectedFile().getAbsolutePath());
                }
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Gagal menyimpan pesan. Pastikan kunci penerima benar.\n" + ex.getMessage(),
                        "Gagal", JOptionPane.ERROR_MESSAGE);
            }
        });

        JPanel center = new JPanel(new BorderLayout(0, 14));
        center.setOpaque(false);

        JPanel msgBlock = new JPanel(new BorderLayout(0, 6));
        msgBlock.setOpaque(false);
        msgBlock.add(createLabel("Tulis pesan anonim kamu"), BorderLayout.NORTH);
        msgBlock.add(msgScroll, BorderLayout.CENTER);

        center.add(msgBlock, BorderLayout.CENTER);
        center.add(receiptBlock, BorderLayout.SOUTH);

        outer.add(keyRow, BorderLayout.NORTH);
        outer.add(center, BorderLayout.CENTER);
        outer.add(sendBtn, BorderLayout.SOUTH);
        return outer;
    }

    private JPanel buildAdminPanel() {
        JPanel outer = createCardPanel();

        JTextField privKeyField = createStyledTextField("keys/admin_private.pem");
        JButton browsePrivBtn = createSecondaryButton("Pilih...");
        browsePrivBtn.addActionListener(e -> chooseFile(privKeyField, false));

        JTextField fileField = createStyledTextField("");
        JButton browseFileBtn = createSecondaryButton("Pilih...");
        browseFileBtn.addActionListener(e -> chooseFile(fileField, false));

        JPanel inputs = new JPanel(new GridLayout(2, 1, 0, 10));
        inputs.setOpaque(false);

        JPanel row1 = new JPanel(new BorderLayout(10, 0));
        row1.setOpaque(false);
        JLabel lbl1 = createLabel("Kunci Pribadi");
        lbl1.setPreferredSize(new Dimension(105, 28));
        row1.add(lbl1, BorderLayout.WEST);
        row1.add(privKeyField, BorderLayout.CENTER);
        row1.add(browsePrivBtn, BorderLayout.EAST);

        JPanel row2 = new JPanel(new BorderLayout(10, 0));
        row2.setOpaque(false);
        JLabel lbl2 = createLabel("File Pesan");
        lbl2.setPreferredSize(new Dimension(105, 28));
        row2.add(lbl2, BorderLayout.WEST);
        row2.add(fileField, BorderLayout.CENTER);
        row2.add(browseFileBtn, BorderLayout.EAST);

        inputs.add(row1);
        inputs.add(row2);

        // Hasil dekripsi
        JLabel statusBadge = new JLabel("Menunggu file pesan dipilih...");
        statusBadge.setFont(new Font("SansSerif", Font.BOLD, 12));
        statusBadge.setForeground(SLATE_MUTED);

        JTextArea outputArea = new JTextArea(8, 40);
        outputArea.setEditable(false);
        outputArea.setLineWrap(true);
        outputArea.setWrapStyleWord(true);
        outputArea.setFont(new Font("SansSerif", Font.PLAIN, 14));
        outputArea.setForeground(SLATE_DARK);
        outputArea.setBackground(FIELD_BG);
        outputArea.setBorder(new EmptyBorder(12, 12, 12, 12));

        JScrollPane outScroll = new JScrollPane(outputArea);
        outScroll.setBorder(new LineBorder(BORDER_SOFT, 1, true));

        JPanel resultBlock = new JPanel(new BorderLayout(0, 6));
        resultBlock.setOpaque(false);
        resultBlock.add(statusBadge, BorderLayout.NORTH);
        resultBlock.add(outScroll, BorderLayout.CENTER);

        JButton decryptBtn = createPrimaryButton("Verifikasi & Buka Pesan");
        decryptBtn.addActionListener(e -> {
            String filePath = fileField.getText().trim();
            if (filePath.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Pilih file pesan (.menfess) terlebih dahulu.");
                return;
            }
            try {
                PrivateKey privKey = KeyManager.loadPrivateKey(privKeyField.getText().trim());
                String content = Files.readString(new File(filePath).toPath());
                CryptoService.MenfessPacket packet = CryptoService.MenfessPacket.deserialize(content);
                String plaintext = CryptoService.decryptMessage(packet, privKey, replayGuard);

                statusBadge.setForeground(STATUS_OK);
                statusBadge.setText("Status: Pesan valid & asli  •  Resi: " + packet.receiptHash.substring(0, 12) + "...");
                outputArea.setForeground(SLATE_DARK);
                outputArea.setText(plaintext);
            } catch (SecurityException se) {
                statusBadge.setForeground(STATUS_ERR);
                statusBadge.setText("Status: Pesan ditolak");
                outputArea.setForeground(STATUS_ERR);
                outputArea.setText(se.getMessage());
            } catch (Exception ex) {
                statusBadge.setForeground(STATUS_ERR);
                statusBadge.setText("Status: Gagal membuka pesan");
                outputArea.setForeground(STATUS_ERR);
                outputArea.setText("File tidak bisa dibuka. Pastikan kunci pribadi benar dan file tidak rusak.");
            }
        });

        outer.add(inputs, BorderLayout.NORTH);
        outer.add(resultBlock, BorderLayout.CENTER);
        outer.add(decryptBtn, BorderLayout.SOUTH);
        return outer;
    }

    private JPanel buildKeySetupPanel() {
        JPanel outer = createCardPanel();

        JTextArea info = new JTextArea(
                "Buat pasangan kunci baru untuk penerima pesan (Admin).\n\n" +
                "• keys/admin_public.pem\n" +
                "  Bagikan file ini ke siapa saja yang ingin mengirim pesan anonim.\n\n" +
                "• keys/admin_private.pem\n" +
                "  Simpan baik-baik secara pribadi. Jangan dibagikan ke orang lain\n" +
                "  dan jangan di-upload ke internet."
        );
        info.setEditable(false);
        info.setLineWrap(true);
        info.setWrapStyleWord(true);
        info.setBackground(FIELD_BG);
        info.setForeground(SLATE_DARK);
        info.setFont(new Font("SansSerif", Font.PLAIN, 13));
        info.setBorder(new CompoundBorder(
                new LineBorder(BORDER_SOFT, 1, true),
                new EmptyBorder(18, 18, 18, 18)
        ));

        JButton genBtn = createPrimaryButton("Buat Pasangan Kunci Baru");
        genBtn.addActionListener(e -> {
            try {
                KeyPair kp = KeyManager.generateRSAKeyPair();
                KeyManager.saveKeyPair(kp, "keys/admin_public.pem", "keys/admin_private.pem");
                JOptionPane.showMessageDialog(this,
                        "Kunci baru berhasil dibuat di folder keys/.\n" +
                        "Sekarang kamu sudah siap mengirim dan menerima pesan.");
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Gagal membuat kunci: " + ex.getMessage(),
                        "Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        outer.add(info, BorderLayout.CENTER);
        outer.add(genBtn, BorderLayout.SOUTH);
        return outer;
    }

    private JPanel createCardPanel() {
        JPanel card = new JPanel(new BorderLayout(16, 16));
        card.setBackground(CARD_BG);
        card.setBorder(new CompoundBorder(
                new LineBorder(BORDER_SOFT, 1, true),
                new EmptyBorder(22, 24, 22, 24)
        ));
        return card;
    }

    private JLabel createLabel(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(new Font("SansSerif", Font.BOLD, 12));
        lbl.setForeground(SLATE_DARK);
        return lbl;
    }

    private JTextField createStyledTextField(String text) {
        JTextField field = new JTextField(text);
        field.setFont(new Font("SansSerif", Font.PLAIN, 13));
        field.setForeground(SLATE_DARK);
        field.setBackground(FIELD_BG);
        field.setBorder(new CompoundBorder(
                new LineBorder(BORDER_SOFT, 1, true),
                new EmptyBorder(7, 10, 7, 10)
        ));
        return field;
    }

    private JButton createPrimaryButton(String text) {
        JButton btn = new JButton(text);
        btn.setBackground(SLATE_DARK);
        btn.setForeground(Color.WHITE);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setFont(new Font("SansSerif", Font.BOLD, 13));
        btn.setPreferredSize(new Dimension(0, 42));
        btn.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) { btn.setBackground(SLATE_HOVER); }
            @Override
            public void mouseExited(MouseEvent e) { btn.setBackground(SLATE_DARK); }
        });
        return btn;
    }

    private JButton createSecondaryButton(String text) {
        JButton btn = new JButton(text);
        btn.setBackground(new Color(238, 234, 225));
        btn.setForeground(SLATE_DARK);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setFont(new Font("SansSerif", Font.BOLD, 12));
        btn.setBorder(new CompoundBorder(
                new LineBorder(BORDER_SOFT, 1, true),
                new EmptyBorder(6, 14, 6, 14)
        ));
        return btn;
    }

    private void chooseFile(JTextField target, boolean saveMode) {
        JFileChooser chooser = new JFileChooser();
        int res = saveMode ? chooser.showSaveDialog(this) : chooser.showOpenDialog(this);
        if (res == JFileChooser.APPROVE_OPTION) {
            target.setText(chooser.getSelectedFile().getAbsolutePath());
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new WhosfessGUI().setVisible(true));
    }
}
