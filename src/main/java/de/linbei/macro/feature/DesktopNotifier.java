package de.linbei.macro.feature;

import de.linbei.macro.MacroModClient;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Notifications of the operating system. The text comes from chat, so it is only ever passed as
 * data (environment variables or separate arguments), never as part of a script.
 */
final class DesktopNotifier {
    private static final String WINDOWS_SCRIPT = String.join(";",
            "$m=[Windows.UI.Notifications.ToastNotificationManager,Windows.UI.Notifications,ContentType=WindowsRuntime]",
            "$x=$m::GetTemplateContent(5)",
            "$t=$x.GetElementsByTagName('text')",
            "$null=$t.Item(0).AppendChild($x.CreateTextNode($env:LINBEI_TITLE))",
            "$null=$t.Item(1).AppendChild($x.CreateTextNode($env:LINBEI_TEXT))",
            "$n=New-Object Windows.UI.Notifications.ToastNotification $x",
            "$m::CreateToastNotifier('{1AC14E77-02E7-4E5D-B744-2EB1AE5198B7}\\WindowsPowerShell\\v1.0\\powershell.exe').Show($n)");
    private static volatile boolean failed;

    private DesktopNotifier() {}

    static void show(String title, String text) {
        if (failed) return;
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        List<String> command;
        if (os.contains("win")) {
            command = List.of("powershell.exe", "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden", "-Command", WINDOWS_SCRIPT);
        } else if (os.contains("mac")) {
            command = List.of("osascript", "-e", "on run argv", "-e", "display notification (item 2 of argv) with title (item 1 of argv)",
                    "-e", "end run", title, text);
        } else {
            command = List.of("notify-send", "-a", "Linbei Mod", "-t", "5000", "--", title, text);
        }
        Thread.startVirtualThread(() -> {
            try {
                ProcessBuilder pb = new ProcessBuilder(command)
                        .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD);
                Map<String, String> env = pb.environment();
                env.put("LINBEI_TITLE", title);
                env.put("LINBEI_TEXT", text);
                int code = pb.start().waitFor();
                if (code != 0) MacroModClient.LOGGER.warn("Desktop notification failed (exit code {})", code);
            } catch (Exception e) {
                failed = true; // no such tool on this system: don't try again
                MacroModClient.LOGGER.warn("Desktop notifications are not available: {}", e.toString());
            }
        });
    }
}
