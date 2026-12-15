package rpg.hero.application;

import java.util.UUID;
import rpg.hero.domain.Hero;
import rpg.hero.domain.HeroId;
import rpg.hero.domain.HeroRepository;
import rpg.item.Armor;
import rpg.item.EquipmentCatalog;
import rpg.item.Item;
import rpg.item.Weapon;

public final class ChangeHeroEquipmentUseCase {
    public enum Action { ADD_ITEM, EQUIP_WEAPON, EQUIP_ARMOR, REMOVE_WEAPON, REMOVE_ARMOR }

    public enum Error {
        FORBIDDEN, HERO_NOT_FOUND, EQUIPMENT_NOT_FOUND, INVENTORY_FULL,
        ITEM_NOT_IN_INVENTORY, EQUIPMENT_NOT_ALLOWED, HERO_DEFEATED
    }

    public static final class Rejected extends RuntimeException {
        private final Error error;

        public Rejected(Error error) {
            super(error.name());
            this.error = error;
        }

        public Error error() {
            return error;
        }
    }

    private final HeroRepository heroes;
    private final HeroOutputMapper mapper;

    public ChangeHeroEquipmentUseCase(HeroRepository heroes, HeroOutputMapper mapper) {
        this.heroes = heroes;
        this.mapper = mapper;
    }

    public HeroOutput execute(String playerId, String heroId, Action action, String equipmentId) {
        Hero hero = findHero(heroId);
        if (!playerId.equals(hero.playerId())) {
            throw new Rejected(Error.FORBIDDEN);
        }

        synchronized (hero) {
            if (action != Action.ADD_ITEM && hero.isDefeated()) {
                throw new Rejected(Error.HERO_DEFEATED);
            }
            switch (action) {
                case ADD_ITEM -> addItem(hero, findItem(equipmentId));
                case EQUIP_WEAPON -> equipWeapon(hero, findItem(equipmentId));
                case EQUIP_ARMOR -> equipArmor(hero, findItem(equipmentId));
                case REMOVE_WEAPON -> hero.equipment().removeWeapon();
                case REMOVE_ARMOR -> hero.equipment().removeArmor();
            }
            heroes.save(hero);
            return mapper.toOutput(hero);
        }
    }

    private Hero findHero(String id) {
        HeroId heroId;
        try {
            heroId = new HeroId(UUID.fromString(id));
        } catch (IllegalArgumentException exception) {
            throw new Rejected(Error.HERO_NOT_FOUND);
        }
        return heroes.findById(heroId).orElseThrow(() -> new Rejected(Error.HERO_NOT_FOUND));
    }

    private static Item findItem(String id) {
        return EquipmentCatalog.find(id).orElseThrow(() -> new Rejected(Error.EQUIPMENT_NOT_FOUND)).item();
    }

    private static void addItem(Hero hero, Item item) {
        if (hero.inventory().isFull()) {
            throw new Rejected(Error.INVENTORY_FULL);
        }
        hero.inventory().add(item);
    }

    private static void equipWeapon(Hero hero, Item item) {
        if (!(item instanceof Weapon weapon)) {
            throw new Rejected(Error.EQUIPMENT_NOT_ALLOWED);
        }
        requirePossession(hero, weapon);
        if (!hero.heroClass().canUse(weapon.getCategory())) {
            throw new Rejected(Error.EQUIPMENT_NOT_ALLOWED);
        }
        hero.equipment().equip(weapon, hero.inventory(), hero.heroClass());
    }

    private static void equipArmor(Hero hero, Item item) {
        if (!(item instanceof Armor armor)) {
            throw new Rejected(Error.EQUIPMENT_NOT_ALLOWED);
        }
        requirePossession(hero, armor);
        if (!hero.heroClass().canUse(armor.getCategory())) {
            throw new Rejected(Error.EQUIPMENT_NOT_ALLOWED);
        }
        hero.equipment().equip(armor, hero.inventory(), hero.heroClass());
    }

    private static void requirePossession(Hero hero, Item item) {
        if (!hero.inventory().contains(item)) {
            throw new Rejected(Error.ITEM_NOT_IN_INVENTORY);
        }
    }
}
