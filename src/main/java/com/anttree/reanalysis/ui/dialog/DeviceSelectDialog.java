package com.anttree.reanalysis.ui.dialog;

import com.anttree.reanalysis.common.Messages;
import com.anttree.reanalysis.common.ReAnalysisException;
import com.anttree.reanalysis.device.AdbClient;
import com.anttree.reanalysis.device.Device;
import com.anttree.reanalysis.ui.Dialogs;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.util.Optional;

/**
 * 설치할 디바이스와 설치 옵션을 고른다.
 */
public final class DeviceSelectDialog {

    /**
     * 사용자가 고른 설치 대상과 옵션.
     */
    public static final class Choice {

        private final Device device;
        private final boolean uninstallFirst;
        private final boolean launchAfterInstall;

        private Choice(Device device, boolean uninstallFirst, boolean launchAfterInstall) {
            this.device = device;
            this.uninstallFirst = uninstallFirst;
            this.launchAfterInstall = launchAfterInstall;
        }

        public Device device() {
            return device;
        }

        public boolean uninstallFirst() {
            return uninstallFirst;
        }

        public boolean launchAfterInstall() {
            return launchAfterInstall;
        }
    }

    private final AdbClient adb;

    public DeviceSelectDialog(AdbClient adb) {
        this.adb = adb;
    }

    public Optional<Choice> show(Component owner, String packageDescription) {
        JComboBox<Device> devices = new JComboBox<>();
        JButton refresh = new JButton(Messages.get("deviceselect.refresh"));
        refresh.addActionListener(event -> loadDevices(owner, devices));
        JPanel devicePanel = new JPanel(new BorderLayout(4, 0));
        devicePanel.add(devices, BorderLayout.CENTER);
        devicePanel.add(refresh, BorderLayout.EAST);
        JCheckBox uninstallFirst = new JCheckBox(Messages.get("deviceselect.uninstallfirst"));
        JCheckBox launch = new JCheckBox(Messages.get("deviceselect.launch"), true);
        loadDevices(owner, devices);
        Form form = new Form()
                .note(packageDescription)
                .add(Messages.get("deviceselect.device"), devicePanel)
                .add("", uninstallFirst)
                .add("", launch);
        while (JOptionPane.showConfirmDialog(owner, form, Messages.get("deviceselect.title"), JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE)
                == JOptionPane.OK_OPTION) {
            Device device = (Device) devices.getSelectedItem();
            if (device != null && device.isReady()) {
                return Optional.of(new Choice(device, uninstallFirst.isSelected(), launch.isSelected()));
            }
            Dialogs.error(owner, Messages.get("deviceselect.error.nodevice"));
        }
        return Optional.empty();
    }

    private void loadDevices(Component owner, JComboBox<Device> devices) {
        devices.removeAllItems();
        try {
            adb.devices().forEach(devices::addItem);
        } catch (ReAnalysisException e) {
            Dialogs.error(owner, e.getMessage());
        }
    }
}
