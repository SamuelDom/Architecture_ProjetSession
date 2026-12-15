package rpg.hero.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import org.junit.jupiter.api.Test;
import rpg.hero.infrastructure.InMemoryHeroRepository;
import rpg.item.Armor;
import rpg.item.Weapon;

class HeroDomainTest {
    private final InMemoryHeroRepository repository = new InMemoryHeroRepository();
    private final HeroFactory factory = new HeroFactory(repository);

    @Test
    void createsHeroWithSpeciesBonusesAndClassHitPoints() {
        Hero hero = factory.create(
                new HeroName("Thorin"), Species.DWARF, HeroClass.WARRIOR,
                new Characteristics(14, 12, 16, 8, 10, 13));

        assertEquals(16, hero.maxHitPoints());
        assertEquals(2, hero.strengthModifier());
        assertEquals(16, hero.currentArmor());
        assertEquals(18, hero.constitution());
        assertEquals("longsword", rpg.item.EquipmentCatalog.idOf(hero.equipment().getMainWeapon()));
        assertEquals("chain-mail", rpg.item.EquipmentCatalog.idOf(hero.equipment().getMainArmor()));
        assertEquals(2, hero.inventory().size());
    }

    @Test
    void rejectsDuplicateHeroNames() {
        HeroName name = new HeroName("Thorin");
        Hero first = factory.create(name, Species.DWARF, HeroClass.WARRIOR,
                new Characteristics(14, 12, 16, 8, 10, 13));
        repository.save(first);

        assertThrows(IllegalArgumentException.class, () -> factory.create(
                name, Species.HUMAN, HeroClass.MAGE,
                new Characteristics(10, 10, 10, 10, 10, 10)));
    }

    @Test
    void repositoryEnforcesCaseInsensitiveUniquenessWhenSaving() {
        Hero first = factory.create(
                new HeroName("Thorin"), Species.DWARF, HeroClass.WARRIOR,
                new Characteristics(14, 12, 16, 8, 10, 13));
        Hero competing = factory.create(
                new HeroName("thorin"), Species.HUMAN, HeroClass.RANGER,
                new Characteristics(10, 10, 10, 10, 10, 10));

        repository.save(first);
        assertThrows(IllegalArgumentException.class, () -> repository.save(competing));
    }

    @Test
    void appliesClassEquipmentRestrictions() {
        Hero mage = factory.create(
                new HeroName("Aria"), Species.ELF, HeroClass.MAGE,
                new Characteristics(10, 12, 12, 16, 12, 10));
        Armor heavyArmor = new Armor("Armure lourde", 16, false);
        mage.inventory().add(heavyArmor);

        assertThrows(IllegalStateException.class,
                () -> mage.equipment().equip(heavyArmor, mage.inventory(), mage.heroClass()));
        assertThrows(IllegalArgumentException.class,
                () -> new HeroName("Mage123"));
    }

    @Test
    void capsSpeciesBonusesAndUsesFloorForNegativeModifiers() {
        Hero dwarf = factory.create(
                new HeroName("Durin"), Species.DWARF, HeroClass.WARRIOR,
                new Characteristics(18, 12, 18, 8, 10, 13));
        assertEquals(20, dwarf.constitution());

        Hero orc = factory.create(
                new HeroName("Grom"), Species.ORC, HeroClass.RANGER,
                new Characteristics(18, 12, 12, 3, 10, 13));
        assertEquals(20, orc.strength());
        assertEquals(2, orc.intelligence());

        Characteristics values = new Characteristics(3, 9, 16, 10, 10, 10);
        assertEquals(-4, values.modifierOf(values.strength()));
        assertEquals(-1, values.modifierOf(values.dexterity()));
        assertEquals(3, values.modifierOf(values.constitution()));
    }

    @Test
    void rejectsChosenCharacteristicsOutsideTheAllowedRange() {
        assertThrows(IllegalArgumentException.class,
                () -> new Characteristics(2, 10, 10, 10, 10, 10));
        assertThrows(IllegalArgumentException.class,
                () -> new Characteristics(10, 10, 10, 10, 10, 19));
    }

    @Test
    void acceptsAccentedNamesAndNamesWithInternalSpaces() {
        assertEquals("Jean Pierre", assertDoesNotThrow(() -> new HeroName("Jean Pierre")).value());
        assertEquals("Éowyn", assertDoesNotThrow(() -> new HeroName("Éowyn")).value());
        assertThrows(IllegalArgumentException.class, () -> new HeroName(" Thorin"));
        assertThrows(IllegalArgumentException.class, () -> new HeroName("Thorin "));
        assertThrows(IllegalArgumentException.class, () -> new HeroName("Thorin!"));
    }
}
