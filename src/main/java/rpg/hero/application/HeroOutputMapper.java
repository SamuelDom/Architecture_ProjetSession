package rpg.hero.application;

import rpg.hero.domain.Hero;
import rpg.item.EquipmentCatalog;

public final class HeroOutputMapper {
    public HeroOutput toOutput(Hero hero) {
        synchronized (hero) {
            var equipment = hero.equipment();
            var inventory = hero.inventory().getItems().stream()
                    .map(EquipmentCatalog::idOf).filter(java.util.Objects::nonNull).toList();
            return new HeroOutput(
                    hero.id().toString(), hero.name().value(), hero.species().name(),
                    hero.heroClass().name(), hero.level(), hero.experience(),
                    hero.currentHitPoints(), hero.maxHitPoints(),
                    hero.currentMagicPoints(), hero.maxMagicPoints(), hero.currentArmor(),
                    EquipmentCatalog.idOf(equipment.getMainWeapon()),
                    EquipmentCatalog.idOf(equipment.getMainArmor()), inventory,
                    hero.strength(), hero.dexterity(), hero.constitution(),
                    hero.intelligence(), hero.wisdom(), hero.charisma());
        }
    }
}
