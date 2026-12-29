package dev.emi.trinkets.api;

import java.util.Map;

public interface TrinketComponent {
    Map<String, Map<String, TrinketInventory>> getInventory();
    void update();
}
