package ac.id.polinema.frontend;

import ac.id.polinema.backend.AuthService;
import ac.id.polinema.backend.User;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.concurrent.ExecutionException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

/** Antarmuka Swing untuk masuk ke akun. */
public final class Login extends JFrame {
    private static final int INPUT_COLUMNS = 24;
    private static final int VERTICAL_PADDING = 20;
    private static final int HORIZONTAL_PADDING = 28;
    private static final int ROW_SPACING = 3;
    private static final int BUTTON_GAP = 6;
    private static final float TITLE_SIZE = 22f;
    private static final String DIALOG_TITLE = "Login Gagal";
    private static final Logger LOGGER = Logger.getLogger(Login.class.getName());
    private final AuthService auth;

    /** Membuat jendela login; kolom email diisi otomatis bila {@code email} tidak kosong. */
    Login(AuthService auth, String email) {
        super("Login - Griya Sprei");
        this.auth = auth;
        setContentPane(loginPage(email));
        RoseTheme.apply(getContentPane());
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        pack();
        setResizable(false);
        setLocationRelativeTo(null);
    }

    /** Membuka form login pada event dispatch thread Swing. */
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new Login(new AuthService(), "").setVisible(true));
    }

    private JPanel loginPage(String initialEmail) {
        JPanel form = createForm();
        JTextField email = new JTextField(initialEmail, INPUT_COLUMNS);
        JPasswordField password = new JPasswordField(INPUT_COLUMNS);
        JLabel title = new JLabel("Griya Sprei");
        title.setFont(title.getFont().deriveFont(Font.BOLD, TITLE_SIZE));
        addRow(form, title);
        addRow(form, new JLabel("Homemade Pillow, Bolster, Sprei, Bedcover, Etc."));
        addField(form, "Email *", email);
        addField(form, "Kata Sandi *", passwordPanel(password));
        addRow(form, new JCheckBox("Ingat saya"));

        JButton submit = new JButton("Masuk ke Akun");
        submit.addActionListener(event -> attemptLogin(submit, email, password));
        getRootPane().setDefaultButton(submit);
        addRow(form, submit);

        JButton toRegister = new JButton("Belum punya akun? Daftar");
        toRegister.addActionListener(event -> openRegister());
        addRow(form, toRegister);
        return form;
    }

    /** Menutup form login dan membuka form pendaftaran. */
    private void openRegister() {
        new Register(auth).setVisible(true);
        dispose();
    }

    private void attemptLogin(JButton submit, JTextField email, JPasswordField password) {
        String enteredEmail = email.getText().trim();
        char[] enteredPassword = password.getPassword();
        if (enteredEmail.isEmpty() || enteredPassword.length == 0) {
            Arrays.fill(enteredPassword, '\0');
            showError("Email dan Kata Sandi harus diisi!");
            return;
        }
        submit.setEnabled(false);
        new SwingWorker<User, Void>() {
            @Override
            protected User doInBackground() throws Exception {
                try {
                    return auth.login(enteredEmail, enteredPassword);
                } finally {
                    Arrays.fill(enteredPassword, '\0');
                }
            }

            @Override
            protected void done() {
                try {
                    onLoggedIn(get());
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    showError("Proses terhenti. Silakan coba lagi.");
                } catch (ExecutionException exception) {
                    password.setText("");
                    showFailure(exception.getCause());
                } finally {
                    submit.setEnabled(true);
                }
            }
        }.execute();
    }

    private void onLoggedIn(User user) {
        JOptionPane.showMessageDialog(this,
                "Selamat datang, " + user.getNama() + " (" + user.getRole() + ")",
                "Login Berhasil", JOptionPane.INFORMATION_MESSAGE);
        if ("CUSTOMER".equalsIgnoreCase(user.getRole())) {
            FormPemesanan.buka(user.getIdUser(), user.getNama());
            dispose();
        }
    }

    private void showFailure(Throwable cause) {
        if (cause instanceof IllegalArgumentException) {
            showError(cause.getMessage());
            return;
        }
        LOGGER.log(Level.WARNING, "Gagal memproses login", cause);
        showError(cause instanceof SQLException
                ? "Database tidak dapat diakses. Periksa koneksi dan konfigurasi PostgreSQL."
                : "Terjadi kesalahan. Silakan coba lagi.");
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, DIALOG_TITLE, JOptionPane.ERROR_MESSAGE);
    }

    private static JPanel passwordPanel(JPasswordField password) {
        JButton toggle = new JButton("Lihat");
        char hiddenEcho = password.getEchoChar();
        toggle.addActionListener(event -> {
            boolean hidden = password.getEchoChar() == hiddenEcho;
            password.setEchoChar(hidden ? (char) 0 : hiddenEcho);
            toggle.setText(hidden ? "Tutup" : "Lihat");
        });
        JPanel panel = new JPanel(new BorderLayout(BUTTON_GAP, 0));
        panel.add(password, BorderLayout.CENTER);
        panel.add(toggle, BorderLayout.EAST);
        return panel;
    }

    private static JPanel createForm() {
        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createEmptyBorder(
                VERTICAL_PADDING, HORIZONTAL_PADDING, VERTICAL_PADDING, HORIZONTAL_PADDING));
        return form;
    }

    private static void addField(JPanel form, String label, Component input) {
        addRow(form, new JLabel(label));
        addRow(form, input);
    }

    private static void addRow(JPanel form, Component component) {
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridx = 0;
        constraints.gridy = form.getComponentCount();
        constraints.fill = GridBagConstraints.HORIZONTAL;
        constraints.weightx = 1;
        constraints.insets = new Insets(ROW_SPACING, 0, ROW_SPACING, 0);
        form.add(component, constraints);
    }
}
