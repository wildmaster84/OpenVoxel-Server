package server.plugin;

/** A connected player, as seen by plugins. */
public class Player {
    private final String name;
    private final String uuid;
    private final String address;

    public Player(String name, String uuid, String address) {
        this.name = name;
        this.uuid = uuid;
        this.address = address;
    }

    public String getName() { return name; }
    public String getUuid() { return uuid; }
    public String getAddress() { return address; }

    @Override public String toString() { return name; }
}
