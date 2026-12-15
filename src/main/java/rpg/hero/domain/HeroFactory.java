package rpg.hero.domain;

import java.util.Objects;
import java.util.UUID;
import rpg.hero.domain.exception.HeroNameAlreadyTakenException;
import rpg.item.Armor;
import rpg.item.EquipmentCatalog;
import rpg.item.Item;
import rpg.item.Weapon;

public final class HeroFactory {
    private final HeroRepository heroRepository;

    public HeroFactory(HeroRepository heroRepository) {
        this.heroRepository = Objects.requireNonNull(heroRepository);
    }

    public Hero create(HeroName name, Species species, HeroClass heroClass,
                       Characteristics characteristics) {
        return create(name, species, heroClass, characteristics, null);
    }

    public Hero create(HeroName name, Species species, HeroClass heroClass,
                       Characteristics characteristics, String playerId) {
        if (heroRepository.existsByName(name)) {
            throw new HeroNameAlreadyTakenException(name.value());
        }
        Hero hero = new Hero(
                new HeroId(UUID.randomUUID()), name, species, heroClass, characteristics, playerId);
        equipStartingEquipment(hero);
        return hero;
    }

    private static void equipStartingEquipment(Hero hero) {
        String weaponId;
        String armorId;
        switch (hero.heroClass()) {
            case WARRIOR -> {
                weaponId = "longsword";
                armorId = "chain-mail";
            }
            case RANGER -> {
                weaponId = "bow";
                armorId = "leather-armor";
            }
            default -> {
                return;
            }
        }

        Weapon weapon = catalogWeapon(weaponId);
        Armor armor = catalogArmor(armorId);
        hero.inventory().add(weapon);
        hero.inventory().add(armor);
        hero.equipment().equip(weapon, hero.inventory(), hero.heroClass());
        hero.equipment().equip(armor, hero.inventory(), hero.heroClass());
    }

    private static Weapon catalogWeapon(String id) {
        Item item = catalogItem(id);
        if (item instanceof Weapon weapon) {
            return weapon;
        }
        throw new IllegalStateException("L'objet " + id + " du catalogue n'est pas une arme.");
    }

    private static Armor catalogArmor(String id) {
        Item item = catalogItem(id);
        if (item instanceof Armor armor) {
            return armor;
        }
        throw new IllegalStateException("L'objet " + id + " du catalogue n'est pas une armure.");
    }

    private static Item catalogItem(String id) {
        return EquipmentCatalog.find(id)
                .map(EquipmentCatalog.Entry::item)
                .orElseThrow(() -> new IllegalStateException(
                        "L'objet initial " + id + " est absent du catalogue."));
    }
}
