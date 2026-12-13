package com.freddyold.fstaffcore.ranks;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * A rank as this plugin understands it: a name, a display prefix (raw
 * string as the admin typed it - MiniMessage gradients included, since
 * MiniMessage is what the rest of the plugin already uses), and a set of
 * permission nodes. Mutable because the GUI edits it in place.
 */
public class Rank {

    private final String name;
    private String prefix;
    private int weight;
    private final Set<String> permissions = new LinkedHashSet<>();

    public Rank(String name, String prefix) {
        this.name = name;
        this.prefix = prefix;
    }

    public int weight() {
        return weight;
    }

    public void weight(int weight) {
        this.weight = weight;
    }

    public String name() {
        return name;
    }

    public String prefix() {
        return prefix;
    }

    public void prefix(String prefix) {
        this.prefix = prefix;
    }

    public Set<String> permissions() {
        return permissions;
    }

    public void addPermission(String permission) {
        permissions.add(permission);
    }

    public void removePermission(String permission) {
        permissions.remove(permission);
    }
}
