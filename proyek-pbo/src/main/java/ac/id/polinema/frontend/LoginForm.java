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
import javax.swing.SwingWorker;

/**
 * Kerangka bersama jendela login. Tampilan dan proses masuknya sama, sedangkan
 * pengecekan peran, halaman tujuan, dan tautan di bawah tombol ditentukan
 * oleh {@link LoginCustomer} dan {@link LoginAdmin}.
 */
abstract class LoginForm extends JFrame {
    private static final long serialVersionUID = 1L;
    private static final int INPUT_COLUMNS = 24;
    private static final int VERTICAL_PADDING = 20;
    private static final int HORIZONTAL_PADDING = 28;
    private static final int ROW_SPACING = 3;
    private static final int BUTTON_GAP = 6;
    private static final float TITLE_SIZE = 22f;
    private static final float ROLE_SIZE = 14f;
    private static final String DIALOG_TITLE = "Login Gagal";
    private static final int MIN_PASSWORD_LENGTH = 8;
    private static final int MAX_PASSWORD_LENGTH = 128;
    private static final int MAX_EMAIL_LENGTH = 150;
    private static final Logger LOGGER = Logger.getLogger(LoginForm.class.getName());
    private final transient AuthService auth;
    private final String roleLabel;
    private final String tagline;

    LoginForm(AuthService auth, String windowTitle, String roleLabel, String tagline) {
        super(windowTitle);
        this.auth = auth;
        this.roleLabel = roleLabel;
        this.tagline = tagline;
    }

    /** Memeriksa email dan kata sandi sesuai peran jendela ini. */
    abstract User masuk(String email, char[] password) throws SQLException;

    /** Dipanggil di event dispatch thread setelah login berhasil. */
    abstract void berhasil(User user);

    /** Menambahkan tautan pindah halaman di bawah tombol masuk. */
    abstract void tambahTautan(JPanel form);

    final AuthService auth() {
        return auth;
    }

    /** Menyusun isi jendela; dipanggil sekali di akhir konstruktor subclass. */
    final void bangun(String initialEmail) {
        setContentPane(loginPage(initialEmail));
        RoseTheme.apply(getContentPane());
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        pack();
        setResizable(false);
        setLocationRelativeTo(null);
    }

    /** Menambahkan tombol tautan ke bagian bawah form. */
    final void tautan(JPanel form, String teks, Runnable aksi) {
        JButton button = new JButton(teks);
        button.addActionListener(event -> aksi.run());
        addRow(form, button);
    }

    private JPanel loginPage(String initialEmail) {
        JPanel form = createForm();
        JTextField email = new JTextField(initialEmail, INPUT_COLUMNS);
        JPasswordField password = new JPasswordField(INPUT_COLUMNS);
        JLabel title = new JLabel("Griya Sprei");
        title.setFont(title.getFont().deriveFont(Font.BOLD, TITLE_SIZE));
        JLabel role = new JLabel(roleLabel);
        role.setFont(role.getFont().deriveFont(Font.BOLD, ROLE_SIZE));
        addRow(form, title);
        addRow(form, role);
        addRow(form, new JLabel(tagline));
        addField(form, "Email *", email);
        addField(form, "Kata Sandi *", passwordPanel(password));
        addRow(form, new JCheckBox("Ingat saya"));

        JButton submit = new JButton("Masuk ke Akun");
        submit.addActionListener(event -> attemptLogin(submit, email, password));
        getRootPane().setDefaultButton(submit);
        addRow(form, submit);

        tambahTautan(form);
        return form;
    }

    private void attemptLogin(JButton submit, JTextField email, JPasswordField password) {
        String enteredEmail = email.getText().trim();
        char[] enteredPassword = password.getPassword();
        if (enteredEmail.isEmpty() || enteredPassword.length == 0) {
            Arrays.fill(enteredPassword, '\0');
            showError("Email dan Kata Sandi harus diisi!");
            return;
        }
        if (enteredEmail.length() > MAX_EMAIL_LENGTH
                || !enteredEmail.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
            Arrays.fill(enteredPassword, '\0');
            showError("Masukkan alamat email yang valid.");
            return;
        }
        if (enteredPassword.length < MIN_PASSWORD_LENGTH
                || enteredPassword.length > MAX_PASSWORD_LENGTH) {
            Arrays.fill(enteredPassword, '\0');
            showError("Kata sandi harus terdiri dari 8 sampai 128 karakter.");
            return;
        }
        submit.setEnabled(false);
        new SwingWorker<User, Void>() {
            @Override
            protected User doInBackground() throws Exception {
                try {
                    return masuk(enteredEmail, enteredPassword);
                } finally {
                    Arrays.fill(enteredPassword, '\0');
                }
            }

            @Override
            protected void done() {
                try {
                    berhasil(get());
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
