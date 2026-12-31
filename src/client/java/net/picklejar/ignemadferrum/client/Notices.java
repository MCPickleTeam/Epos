package net.picklejar.ignemadferrum.client;

public enum Notices {
    TERRITORY("territory", "notice_territory"),
    SETTLEMENT("settlement", "notice_settlement"),
    DEPOSIT("deposit", "notice_deposit"),
    KNOWLEDGE("knowledge", "notice_knowledge"),
    SMITHING("smithing", "notice_smithing"),
    HINTS("hints", "show_hints");

    private final String key;
    final String property;
    boolean chosen = true;

    Notices(String key, String property) {
        this.key = key;
        this.property = property;
    }

    String label() {
        return "settings.epos.notices." + key;
    }

    boolean on() {
        ClientSettings.load();
        return ClientSettings.showNotices && chosen;
    }

    void turn() {
        chosen = !chosen;
        silence();
    }

    static void turnAll() {
        ClientSettings.showNotices = !ClientSettings.showNotices;
        silence();
    }

    private static void silence() {
        TerritoryToast.silence();
        HintNote.silence();
    }
}
