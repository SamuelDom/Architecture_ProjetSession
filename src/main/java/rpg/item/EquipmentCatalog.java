package rpg.item;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import rpg.hero.domain.WeaponCategory;

public final class EquipmentCatalog {
    public record Entry(String id, Item item) {}

    private static final List<Entry> ENTRIES = List.of(
            new Entry("longsword", new Weapon("Épée longue", 8, "FOR", WeaponCategory.SWORD)),
            new Entry("axe", new Weapon("Hache", 10, "FOR", WeaponCategory.AXE)),
            new Entry("mace", new Weapon("Masse", 6, "FOR", WeaponCategory.MACE)),
            new Entry("dagger", new Weapon("Dague", 4, "DEX", WeaponCategory.DAGGER)),
            new Entry("bow", new Weapon("Arc", 8, "DEX", WeaponCategory.BOW)),
            new Entry("staff", new Weapon("Bâton", 6, "FOR", WeaponCategory.STAFF)),
            new Entry("leather-armor", new Armor("Armure de cuir", 11, true)),
            new Entry("chain-mail", new Armor("Armure de mailles", 16, false)),
            new Entry("healing-potion", new Potion("Potion de soin", 4, 2)));

    private static final Map<String, Entry> BY_ID = ENTRIES.stream()
            .collect(Collectors.toUnmodifiableMap(Entry::id, Function.identity()));
    private static final Map<Item, String> BY_ITEM = ENTRIES.stream()
            .collect(Collectors.toUnmodifiableMap(Entry::item, Entry::id));

    private EquipmentCatalog() {}

    public static List<Entry> entries() {
        return ENTRIES;
    }

    public static Optional<Entry> find(String id) {
        return Optional.ofNullable(BY_ID.get(id));
    }

    public static String idOf(Item item) {
        return item == null ? null : BY_ITEM.get(item);
    }
}
