package pl.lordtricker.ltzcheck.client.config;

public class Config {

    public boolean attackDelayTutorEnabled = false;
    public boolean attackDelayTutorSoundEnabled = true;
    public boolean attackDelayTutorTextEnabled = true;

    // Wzorce regex do wyciągania nicków z wiadomości serwera/czatu
    public java.util.List<String> chatNamePatterns = new java.util.ArrayList<>();
}
