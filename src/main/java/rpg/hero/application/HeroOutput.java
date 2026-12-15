package rpg.hero.application;

import java.util.List;

public record HeroOutput(
        String id, String name, String species, String heroClass,
        int level, int experience,
        int currentHitPoints, int maxHitPoints,
        int currentMagicPoints, int maxMagicPoints,
        int armorClass, String weaponId, String armorId, List<String> inventory,
        int strength, int strengthModifier,
        int dexterity, int dexterityModifier,
        int constitution, int constitutionModifier,
        int intelligence, int intelligenceModifier,
        int wisdom, int wisdomModifier,
        int charisma, int charismaModifier) {
}
