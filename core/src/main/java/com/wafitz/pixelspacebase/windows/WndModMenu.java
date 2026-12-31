/*
 * Pixel Spacebase - exploration tools.
 * Copyright (C) 2026
 * Licensed under the GNU General Public License v3.0 or later.
 */
package com.wafitz.pixelspacebase.windows;

import com.wafitz.pixelspacebase.SpacebaseRun;
import com.wafitz.pixelspacebase.actors.mobs.Mob;
import com.wafitz.pixelspacebase.items.Heap;
import com.wafitz.pixelspacebase.items.Item;
import com.wafitz.pixelspacebase.scenes.GameScene;
import com.wafitz.pixelspacebase.sprites.ItemSprite;
import com.watabou.noosa.Image;

import java.util.ArrayList;
import java.util.List;

/**
 * Developer-only exploration menu. Uses the game's own item and character
 * sprites, and keeps the catalogue paginated for small phone screens.
 */
public class WndModMenu extends WndOptions {

    private static final int PAGE_SIZE = 4;

    private static final String[] MOBS = {
        "Xenomorph", "Albino", "OuterColonyScout", "MaintenanceCrawler",
        "ReplicatorSwarm", "RupturedCrewSuit", "Jawar", "JawarScavenger",
        "OuterColonyPsion", "BithAcolyte", "SiphonDrone", "OuterColonyShockTrooper",
        "ShieldedShockTrooper", "Facehugger", "Elemental", "JedaKnight",
        "Senior", "SignalLeech", "WarMachine", "SignalSiren", "Scorpio",
        "Acidic", "Eye", "FeralShapeshifter"
    };

    private static final String[] BOSSES = {
        "FeralShapeshifter", "MaskedPrisoner", "DM300",
        "HolodeckMonarch", "ContainmentMass"
    };

    private static final String[] ITEMS = {
        "MedigelContainer", "MedigelDroplet", "Parts", "Torch",
        "Powercell", "ArmorKit", "Bomb", "DroneController",
        "EscapePodOverride", "PetCarrier", "TrainingManual", "WeakForcefield",
        "food.SynthesizedFood", "food.AlienPod", "plasmids.HealingPlasmid",
        "plasmids.CloakPlasmid", "plasmids.CryoGrenade", "plasmids.FireGrenade",
        "upgrades.Upgrade", "upgrades.RepairUpgrade", "upgrades.MappingUpgrade",
        "equippablemodules.BiologicalDetector", "equippablemodules.GravityGun",
        "weapon.melee.Spanner", "weapon.melee.BrightSaber", "weapon.melee.Dagger",
        "blasters.LazerGun", "blasters.FreezeThrower", "armor.SpaceSuit",
        "armor.HunterSpaceSuit"
    };

    public WndModMenu() {
        super("Exploration Mod Menu", "Choose a catalogue:",
                "Items", "Mobs", "Bosses");
    }

    @Override
    protected void onSelect(int index) {
        if (index == 0) showPage(Kind.ITEM, 0);
        else if (index == 1) showPage(Kind.MOB, 0);
        else if (index == 2) showPage(Kind.BOSS, 0);
    }

    private enum Kind { ITEM, MOB, BOSS }

    private static void showPage(final Kind kind, final int page) {
        final String[] source = kind == Kind.ITEM ? ITEMS : kind == Kind.MOB ? MOBS : BOSSES;
        final int start = page * PAGE_SIZE;
        final int end = Math.min(source.length, start + PAGE_SIZE);
        final List<String> names = new ArrayList<String>();
        final List<Image> icons = new ArrayList<Image>();
        final List<Integer> sourceIndexes = new ArrayList<Integer>();

        for (int i = start; i < end; i++) {
            String name = source[i];
            try {
                if (kind == Kind.ITEM) {
                    Class<?> type = Class.forName("com.wafitz.pixelspacebase.items." + name);
                    Item item = Item.virtual(type.asSubclass(Item.class));
                    if (item == null) continue;
                    names.add(item.name());
                    icons.add(new ItemSprite(item));
                } else {
                    Class<?> type = Class.forName("com.wafitz.pixelspacebase.actors.mobs." + name);
                    Mob mob = type.asSubclass(Mob.class).newInstance();
                    names.add(mob.name);
                    icons.add(mob.sprite());
                }
                sourceIndexes.add(i);
            } catch (Exception ignored) {
                // A missing optional catalogue entry should not break the menu.
            }
        }

        final int entityCount = names.size();
        if (page > 0) {
            names.add("Previous page");
            icons.add(null);
        }
        if (end < source.length) {
            names.add("Next page");
            icons.add(null);
        }
        names.add("Back to categories");
        icons.add(null);

        Image[] imageArray = icons.subList(0, entityCount).toArray(new Image[entityCount]);
        GameScene.show(new WndOptions(
                kind == Kind.ITEM ? "Items" : kind == Kind.MOB ? "Mobs" : "Bosses",
                "Page " + (page + 1) + " — select an entry to add it to the current level.",
                imageArray,
                names.toArray(new String[names.size()])
        ) {
            @Override
            protected void onSelect(int selected) {
                if (selected < entityCount) {
                    int sourceIndex = sourceIndexes.get(selected);
                    if (kind == Kind.ITEM) giveItem(ITEMS[sourceIndex]);
                    else spawnMob(kind == Kind.BOSS ? BOSSES[sourceIndex] : MOBS[sourceIndex]);
                    showPage(kind, page);
                } else {
                    int navigationIndex = selected - entityCount;
                    boolean hasPrevious = page > 0;
                    boolean hasNext = end < source.length;
                    if (hasPrevious && navigationIndex == 0) {
                        showPage(kind, page - 1);
                    } else if (hasNext && navigationIndex == (hasPrevious ? 1 : 0)) {
                        showPage(kind, page + 1);
                    } else {
                        GameScene.show(new WndModMenu());
                    }
                }
            }
        });
    }

    private static void giveItem(String className) {
        try {
            Class<?> type = Class.forName("com.wafitz.pixelspacebase.items." + className);
            Item item = Item.virtual(type.asSubclass(Item.class));
            if (item == null) return;
            item.quantity(1);
            if (!item.doPickUp(SpacebaseRun.hero)) {
                Heap heap = SpacebaseRun.level.drop(item, SpacebaseRun.hero.pos);
                GameScene.add(heap);
            }
        } catch (Exception ignored) {
            // Unsupported abstract or special items are skipped safely.
        }
    }

    private static void spawnMob(String className) {
        try {
            Class<?> type = Class.forName("com.wafitz.pixelspacebase.actors.mobs." + className);
            Mob mob = type.asSubclass(Mob.class).newInstance();
            int cell = SpacebaseRun.level.randomRespawnCell();
            if (cell < 0) return;
            mob.pos = cell;
            GameScene.add(mob);
        } catch (Exception ignored) {
            // Unsupported special encounters are skipped safely.
        }
    }
}
