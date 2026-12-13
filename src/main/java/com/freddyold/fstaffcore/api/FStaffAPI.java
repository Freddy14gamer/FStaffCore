package com.freddyold.fstaffcore.api;

import java.util.UUID;

/**
 * Public read-only API for other plugins on the same server (like the
 * missions plugin or Enganche) to query staff state without depending on
 * commands or internal classes. Obtain it via Bukkit's ServicesManager:
 *
 *   RegisteredServiceProvider&lt;FStaffAPI&gt; provider =
 *       Bukkit.getServicesManager().getRegistration(FStaffAPI.class);
 *   if (provider != null) {
 *       FStaffAPI api = provider.getProvider();
 *   }
 *
 * Only registered if integrations.public-api is enabled in config.yml.
 */
public interface FStaffAPI {

    boolean isInStaffMode(UUID playerUuid);

    boolean isVanished(UUID playerUuid);

    boolean isSuperVanished(UUID playerUuid);

    int onlineStaffCount();
}
