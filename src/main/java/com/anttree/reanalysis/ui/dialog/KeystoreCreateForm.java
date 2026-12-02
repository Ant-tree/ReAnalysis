package com.anttree.reanalysis.ui.dialog;

import com.anttree.reanalysis.common.AppLog;
import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.common.ReAnalysisException;
import com.anttree.reanalysis.sign.KeystoreGenerator;
import com.anttree.reanalysis.ui.Dialogs;

import javax.swing.JOptionPane;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import java.awt.Component;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;

/**
 * 새 PKCS12 키스토어를 만드는 폼.
 */
final class KeystoreCreateForm {

    /**
     * @return 만든 키스토어 경로. 취소하면 null
     */
    Path show(Component owner) {
        JTextField path = new JTextField(Paths.get(System.getProperty("user.home"), "reanalysis.p12").toString(), 28);
        JTextField alias = new JTextField("reanalysis", 16);
        JPasswordField password = new JPasswordField(20);
        JPasswordField confirm = new JPasswordField(20);
        JTextField commonName = new JTextField("ReAnalysis", 20);
        JTextField organization = new JTextField("", 20);
        JTextField country = new JTextField("KR", 4);
        Form form = new Form()
                .add(Messages.get("keystorecreate.path"), Form.withBrowse(path, false))
                .add(Messages.get("keystorecreate.alias"), alias)
                .add(Messages.get("keystorecreate.password"), password)
                .add(Messages.get("keystorecreate.confirm"), confirm)
                .add(Messages.get("keystorecreate.commonname"), commonName)
                .add(Messages.get("keystorecreate.organization"), organization)
                .add(Messages.get("keystorecreate.country"), country)
                .note(Messages.get("keystorecreate.note"));
        while (JOptionPane.showConfirmDialog(owner, form, Messages.get("keystorecreate.title"), JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE)
                == JOptionPane.OK_OPTION) {
            char[] first = password.getPassword();
            char[] second = confirm.getPassword();
            try {
                if (!Arrays.equals(first, second)) {
                    throw new ReAnalysisException(Messages.get("keystorecreate.error.mismatch"));
                }
                Path target = Paths.get(path.getText().trim());
                new KeystoreGenerator().generate(target, alias.getText().trim(), first, distinguishedName(commonName, organization, country));
                AppLog.success(Messages.get("keystorecreate.log.created", target));
                return target;
            } catch (ReAnalysisException e) {
                Dialogs.error(owner, e.getMessage());
            } finally {
                Arrays.fill(first, '\0');
                Arrays.fill(second, '\0');
            }
        }
        return null;
    }

    private static String distinguishedName(JTextField commonName, JTextField organization, JTextField country) {
        StringBuilder name = new StringBuilder("CN=").append(escape(commonName.getText().trim()));
        if (!organization.getText().isBlank()) {
            name.append(", O=").append(escape(organization.getText().trim()));
        }
        if (!country.getText().isBlank()) {
            name.append(", C=").append(escape(country.getText().trim()));
        }
        return name.toString();
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace(",", "\\,").replace("=", "\\=");
    }
}
