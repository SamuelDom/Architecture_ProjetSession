package rpg.hero.application;

import rpg.hero.domain.Hero;
import rpg.item.EquipmentCatalog;

public final class HeroOutputMapper {
    public HeroOutput toOutput(Hero hero) {
        synchronized (hero) {
            var equipment = hero.equipment();
            var inventory = hero.inventory().getItems().stream()
                    .map(item -> {
                        String id = EquipmentCatalog.idOf(item);
                        return id == null ? item.getName() : id;
                    }).toList();
            return new HeroOutput(
                    hero.id().toString(), hero.name().value(), hero.species().name(),
                    hero.heroClass().name(), hero.level(), hero.experience(),
                    hero.currentHitPoints(), hero.maxHitPoints(),
                    hero.currentMagicPoints(), hero.maxMagicPoints(), hero.currentArmor(),
                    EquipmentCatalog.idOf(equipment.getMainWeapon()),
                    EquipmentCatalog.idOf(equipment.getMainArmor()), inventory,
                    hero.strength(), hero.strengthModifier(),
                    hero.dexterity(), hero.dexterityModifier(),
                    hero.constitution(), hero.abilityModifier("CON"),
                    hero.intelligence(), hero.abilityModifier("INT"),
                    hero.wisdom(), hero.abilityModifier("WIS"),
                    hero.charisma(), hero.abilityModifier("CHA"));
        }
    }
}
