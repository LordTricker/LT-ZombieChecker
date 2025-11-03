package pl.lordtricker.ltzcheck.client.config;

public class ModSettings {

    public static boolean attackDelayTutorEnabled = false;
    public static boolean attackDelayTutorSoundEnabled = true;
    public static boolean attackDelayTutorTextEnabled = true;
    public static java.util.List<String> chatNamePatterns = new java.util.ArrayList<>();

    public static void save() {
        Config cfg = toConfig();
        ConfigLoader.saveConfig(cfg);
        System.out.println("[ModSettings] Saved -> ltzcheck-config.json");
    }

    public static void load() {
        Config cfg = ConfigLoader.loadConfig();
        applyFrom(cfg);
        System.out.println("[ModSettings] Loaded <- ltzcheck-config.json");
    }

    public static Config toConfig() {
        Config cfg = new Config();
        cfg.attackDelayTutorEnabled = attackDelayTutorEnabled;
        cfg.attackDelayTutorSoundEnabled = attackDelayTutorSoundEnabled;
        cfg.attackDelayTutorTextEnabled = attackDelayTutorTextEnabled;
        cfg.chatNamePatterns.clear();
        if (chatNamePatterns != null) cfg.chatNamePatterns.addAll(chatNamePatterns);
        return cfg;
    }

    public static void applyFrom(Config cfg) {
        attackDelayTutorEnabled = cfg.attackDelayTutorEnabled;
        attackDelayTutorSoundEnabled = cfg.attackDelayTutorSoundEnabled;
        attackDelayTutorTextEnabled = cfg.attackDelayTutorTextEnabled;
        chatNamePatterns = (cfg.chatNamePatterns != null) ? new java.util.ArrayList<>(cfg.chatNamePatterns) : new java.util.ArrayList<>();
    }
}
