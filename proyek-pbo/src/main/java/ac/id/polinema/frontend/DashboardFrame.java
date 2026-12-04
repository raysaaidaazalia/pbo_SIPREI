package ac.id.polinema.frontend;

import ac.id.polinema.backend.User;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

/**
 * Kerangka bersama dashboard: judul, sapaan, daftar menu, dan tombol keluar.
 * Isi menu ditentukan oleh {@link DashboardCustomer} dan {@link DashboardAdmin}.
 */
abstract class DashboardFrame extends JFrame {
    private static final long serialVersionUID = 1L;
    private static final int PADDING = 24;
    private static final int GAP = 12;
    private static final int MIN_WIDTH = 460;
    private static final float TITLE_SIZE = 22f;
    private final JPanel menu = new JPanel(new GridLayout(0, 1, 0, GAP));
    private final transient List<JFrame> formTerbuka = new ArrayList<>();

    DashboardFrame(String windowTitle, String judul, User user) {
        super(windowTitle);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        JPanel root = new JPanel(new BorderLayout(0, GAP));
        root.setBorder(BorderFactory.createEmptyBorder(PADDING, PADDING, PADDING, PADDING));
        root.add(header(judul, user), BorderLayout.NORTH);
        root.add(menu, BorderLayout.CENTER);

        JButton keluar = new JButton("Keluar");
        keluar.addActionListener(event -> keluar());
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        footer.add(keluar);
        root.add(footer, BorderLayout.SOUTH);
        setContentPane(root);
    }

    /** Dipanggil setelah pengguna keluar; membuka kembali jendela login yang sesuai. */
    abstract void bukaLogin();

    /** Menambahkan satu tombol menu dengan judul dan keterangan singkat. */
    final void tambahMenu(String judul, String keterangan, Runnable aksi) {
        JButton button = new JButton("<html><b>" + judul + "</b><br>" + keterangan + "</html>");
        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.setPreferredSize(new Dimension(0, 64));
        button.addActionListener(event -> aksi.run());
        menu.add(button);
    }

    /** Menerapkan tema dan ukuran jendela; dipanggil di akhir konstruktor subclass. */
    final void selesai() {
        setUndecorated(true);
        RoseTheme.apply(getContentPane());
        pack();
        setMinimumSize(new Dimension(MIN_WIDTH, getHeight()));
        setLocationRelativeTo(null);
    }

    /**
     * Membuka form baru, atau memfokuskan form yang sama bila masih terbuka,
     * sehingga satu menu tidak membuka banyak jendela kembar.
     */
    final JFrame bukaAtauFokus(JFrame yangAda, Supplier<JFrame> pembuat) {
        if (yangAda != null && yangAda.isDisplayable()) {
            yangAda.setState(JFrame.NORMAL);
            yangAda.toFront();
            return yangAda;
        }
        JFrame baru = pembuat.get();
        formTerbuka.add(baru);
        baru.setVisible(true);
        return baru;
    }

    private void keluar() {
        int pilihan = JOptionPane.showConfirmDialog(this, "Yakin ingin keluar dari akun ini?",
                "Keluar", JOptionPane.YES_NO_OPTION);
        if (pilihan != JOptionPane.YES_OPTION) {
            return;
        }
        for (JFrame form : formTerbuka) {
            form.dispose();
        }
        dispose();
        bukaLogin();
    }

    private static JPanel header(String judul, User user) {
        JLabel title = new JLabel(judul);
        title.setFont(title.getFont().deriveFont(Font.BOLD, TITLE_SIZE));
        JPanel panel = new JPanel(new GridLayout(0, 1, 0, 2));
        panel.add(title);
        panel.add(new JLabel("Selamat datang, " + user.getNama()));
        panel.add(new JLabel(user.getEmail() + "  |  " + user.getRole()));
        return panel;
    }
}
