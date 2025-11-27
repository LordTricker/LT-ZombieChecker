package pl.lordtricker.ltzcheck.client.tracking;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import pl.lordtricker.ltzcheck.client.config.ModSettings;

public class PlayerTracker {
    private static boolean tracking = false;
    private static final Set<String> seenBySightNames = new HashSet<>();
    private static final Set<String> seenByChatNames = new HashSet<>();
    private static long startTimeMs = 0L;
    private static boolean debugEnabled = false;
    private static boolean suppressIncoming = false; // avoid recursion on our own messages
    private static final java.util.ArrayDeque<String> debugQueue = new java.util.ArrayDeque<>();

    public static void start(MinecraftClient client) {
        seenBySightNames.clear();
        seenByChatNames.clear();
        tracking = true;
        startTimeMs = System.currentTimeMillis();
        sendClientMessage(client, "[LT-ZombieChecker] Liczenie graczy: START");
    }

    public static void stop(MinecraftClient client) {
        if (!tracking) {
            sendClientMessage(client, "[LT-ZombieChecker] Licznik nie byl aktywny.");
            return;
        }
        tracking = false;
        startTimeMs = 0L;

        int eye = seenBySightNames.size();
        int chatOnly = 0;
        for (String n : seenByChatNames) {
            if (!seenBySightNames.contains(n)) chatOnly++;
        }
        Set<String> union = new HashSet<>(seenBySightNames);
        union.addAll(seenByChatNames);
        int total = union.size();

        sendClientMessage(client, "[LT-ZombieChecker] Podsumowanie:");
        sendClientMessage(client, " - Naocznie: " + eye);
        sendClientMessage(client, " - Z chatu: " + chatOnly);
        sendClientMessage(client, " - Lacznie: " + total);
    }

    public static void onClientTick(MinecraftClient client) {
        if (!tracking || client == null || client.world == null) return;
        // Flush queued debug messages (delayed by one tick) to keep log order nice
        if (debugEnabled && !debugQueue.isEmpty()) {
            int bursts = 0;
            while (!debugQueue.isEmpty() && bursts < 10) {
                String msg = debugQueue.pollFirst();
                sendClientMessage(client, msg);
                bursts++;
            }
        }
        ClientPlayerEntity self = client.player;
        if (self == null) return;
        for (PlayerEntity p : client.world.getPlayers()) {
            if (p == null) continue;
            if (p == self) continue;
            String name = safeName(p.getName());
            if (name != null && !name.isEmpty()) {
                seenBySightNames.add(name);
            }
        }
    }

    public static void onChatMessage(MinecraftClient client, Text message, UUID senderId) {
        if (!tracking || message == null) return;
        if (suppressIncoming) return; // ignore our own messages

        // 1) try add sender name by UUID
        if (senderId != null) {
            String name = resolveName(client, senderId);
            if (name != null && !name.isEmpty()) {
                addChatName(name);
            }
        }
        // 2) parse content (may contain multiple lines)
        String raw = message.getString();
        if (raw == null || raw.isEmpty()) return;
        if (raw.contains("[LTZ DEBUG]") || raw.contains("LT-ZombieChecker")) return; // skip our messages

        String[] lines = raw.split("\n");
        for (String line : lines) {
            String s = sanitizeLine(line);
            Set<String> before = debugEnabled ? new LinkedHashSet<>(seenByChatNames) : null;

            // Grab last token before » if present
            int arrow = s.indexOf('\u00BB');
            if (arrow > 0) {
                String beforeArrow = s.substring(0, arrow).trim();
                String[] toks = beforeArrow.split("\\s+");
                for (int i = toks.length - 1; i >= 0; i--) {
                    String cand = toks[i].replaceAll("[\\[\\]<>:»]+", "");
                    if (isLikelyPlayerName(cand)) {
                        addChatName(cand);
                        break;
                    }
                }
            }

            // Regex-based extraction
            for (String found : extractNamesByRegex(s)) {
                addChatName(found);
            }

            // Debug message with what was added from this line
            if (debugEnabled && client != null && client.player != null && before != null) {
                Set<String> added = new LinkedHashSet<>(seenByChatNames);
                added.removeAll(before);
                String dbg = "[LTZ DEBUG] line='" + truncate(s, 80) + "' added=" + added + " (+" + added.size() + ")";
                enqueueDebug(dbg);
            }
        }
    }

    private static boolean addChatName(String name) {
        if (name == null) return false;
        if (seenBySightNames.contains(name)) return false;
        return seenByChatNames.add(name);
    }

    private static String resolveName(MinecraftClient client, UUID uuid) {
        if (client == null) return null;
        if (client.world != null) {
            PlayerEntity pe = client.world.getPlayerByUuid(uuid);
            if (pe != null) {
                String n = safeName(pe.getName());
                if (n != null && !n.isEmpty()) return n;
            }
        }
        ClientPlayNetworkHandler nh = client.getNetworkHandler();
        if (nh != null) {
            PlayerListEntry entry = nh.getPlayerListEntry(uuid);
            if (entry != null && entry.getProfile() != null && entry.getProfile().getName() != null) {
                return entry.getProfile().getName();
            }
        }
        return null;
    }

    private static List<String> extractNamesByRegex(String text) {
        List<String> out = new ArrayList<>();
        List<String> patterns = new ArrayList<>();
        if (ModSettings.chatNamePatterns != null) patterns.addAll(ModSettings.chatNamePatterns);

        // Built-in patterns (generic, no anchors)
        patterns.add("(?i)(?:\\[.{1,6}\\]\\s*)?(?:gracz\\s+)?([A-Za-z0-9_]{3,16})\\s+zabi\\S*\\s+([A-Za-z0-9_]{3,16})");
        // samobojstwa: popełni/popeni/pope...ni (różne literówki) + samob... (różne warianty)
        patterns.add("(?i)(?:gracz\\s+)?([A-Za-z0-9_]{3,16})\\s+pope\\S*ni\\s+samob\\S*");
        // dodatkowo: dowolny tekst po 'Gracz <nick>', a dalej gdzieś 'samob'
        patterns.add("(?i)(?:gracz\\s+)?([A-Za-z0-9_]{3,16}).*samob\\S*");
        patterns.add("(?i)(?:gracz\\s+)?([A-Za-z0-9_]{3,16})\\s+otworzy\\S*\\s+.*skrzy\\S*");
        patterns.add("(?i)(?:gracz\\s+)?([A-Za-z0-9_]{3,16})\\s+otworzy\\S*\\s+.*dyni\\S*");
        // zakup: tylko gdy linia zaczyna sie od nicku (zeby nie lapać 'Chcesz zakupi ...')
        patterns.add("(?i)^([A-Za-z0-9_]{3,16})\\s+zakupi\\S*\\s+.+");
        // chat formats
        patterns.add("([A-Za-z0-9_]{3,16})\\s*\u00BB\\s+.+");
        patterns.add("\\[[^\\]]*\\]\\s*([A-Za-z0-9_]{3,16})\\s*\u00BB\\s+.+");
        patterns.add("<([A-Za-z0-9_]{3,16})>\\s+.+");
        patterns.add("([A-Za-z0-9_]{3,16})\\s*:\\s+.+");

        for (String patternStr : patterns) {
            try {
                Pattern pattern = Pattern.compile(patternStr);
                Matcher m = pattern.matcher(text);
                while (m.find()) {
                    int gc = m.groupCount();
                    for (int i = 1; i <= gc; i++) {
                        String g = m.group(i);
                        if (g != null) {
                            String name = g.trim();
                            if (isLikelyPlayerName(name)) {
                                out.add(name);
                            }
                        }
                    }
                }
            } catch (Exception ignored) {
            }
        }
        // No generic fallback tokenization to avoid false positives
        return out;
    }

    private static String sanitizeLine(String line) {
        if (line == null) return "";
        String s = line;
        s = s.replaceAll("\u00A7.", ""); // remove color codes
        s = s.replaceFirst("^(?:\\[[^\\]]+\\]\\s*)+", ""); // drop [System] [CHAT] etc at start
        return s.trim();
    }

    private static boolean isLikelyPlayerName(String name) {
        if (name == null) return false;
        if (!name.matches("[A-Za-z0-9_]{3,16}")) return false;
        String up = name.toUpperCase(Locale.ROOT);
        if (up.equals("SYSTEM") || up.equals("CHAT") || up.equals("GRACZ")) return false;
        if (up.equals("VIP") || up.equals("SVIP") || up.equals("GVIP") || up.equals("ADMIN") || up.equals("MOD")) return false;
        // Stopwords (tylko ogólne słowa z auto-wiadomości)
        String low = name.toLowerCase(Locale.ROOT);
        if (low.equals("rozpoczynam") || low.equals("wysylanie") || low.equals("wysyanie") || low.equals("zakonczone") || low.equals("zakoczone")
                || low.equals("chcesz") || low.equals("odwied") || low.equals("strone") || low.equals("pvpstar")) return false;
        return true;
    }

    private static String safeName(Text t) {
        return t == null ? null : t.getString();
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        if (s.length() <= max) return s;
        return s.substring(0, Math.max(0, max - 3)) + "...";
    }

    public static void toggleDebug(MinecraftClient client) {
        debugEnabled = !debugEnabled;
        sendClientMessage(client, "[LT-ZombieChecker] Debug: " + (debugEnabled ? "ON" : "OFF"));
    }

    public static boolean isDebugEnabled() {
        return debugEnabled;
    }

    public static boolean isTracking() {
        return tracking;
    }

    public static int getEyeCount() {
        return seenBySightNames.size();
    }

    public static int getChatOnlyCount() {
        int chatOnly = 0;
        for (String n : seenByChatNames) {
            if (!seenBySightNames.contains(n)) chatOnly++;
        }
        return chatOnly;
    }

    public static int getTotalCount() {
        Set<String> union = new HashSet<>(seenBySightNames);
        union.addAll(seenByChatNames);
        return union.size();
    }

    public static long getElapsedSeconds() {
        if (!tracking || startTimeMs == 0L) return 0L;
        long now = System.currentTimeMillis();
        long diff = Math.max(0L, now - startTimeMs);
        return diff / 1000L;
    }

    public static String getElapsedFormatted() {
        long total = getElapsedSeconds();
        long h = total / 3600L;
        long m = (total % 3600L) / 60L;
        long s = total % 60L;
        if (h > 0) return String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s);
        return String.format(Locale.ROOT, "%02d:%02d", m, s);
    }

    private static void sendClientMessage(MinecraftClient client, String msg) {
        if (client == null || client.player == null || msg == null) return;
        boolean prev = suppressIncoming;
        suppressIncoming = true;
        try {
            client.player.sendMessage(Text.literal(msg), false);
        } finally {
            suppressIncoming = prev;
        }
    }

    private static void enqueueDebug(String msg) {
        if (msg == null) return;
        // Cap to avoid unbounded growth
        if (debugQueue.size() > 100) debugQueue.pollFirst();
        debugQueue.addLast(msg);
    }
}
