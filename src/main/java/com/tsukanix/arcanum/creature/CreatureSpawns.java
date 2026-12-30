package com.tsukanix.arcanum.creature;

import java.util.function.BiPredicate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.tsukanix.arcanum.ore.WorldLands;
import com.tsukanix.arcanum.Arcanum;

import net.minecraft.sounds.SoundEvent;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Où et quand viennent les monstres des mondes : dans les terrains du minerai de leur monde, à côté d'un monstre du jeu qui vient d'y
 * apparaître. Ils suivent donc toutes les règles du jeu (nuit, distance, nombre) sans rien chercher eux-mêmes.
 */
public final class CreatureSpawns {
	/** Part des monstres apparus près de la lave qui amènent un Scorion ou un Souffleur : un peu moins qu'un zombie ou un creeper. */
	private static final float COMMON = 0.16F;
	/** Un petit boss de chaque monde dans une région, un jour sur cinq environ. */
	private static final int DAYS = 5;
	private static final int REGION = 512;
	private static final int LAVA = 8;
	private static final int GEODE = 16;

	public static final EntityType<Scorion> SCORION = type("scorion", EntityType.Builder.<Scorion>of(Scorion::new, MobCategory.MONSTER).sized(1.1F, 0.75F));
	public static final EntityType<Souffleur> SOUFFLEUR = type("souffleur", EntityType.Builder.<Souffleur>of(Souffleur::new, MobCategory.MONSTER).sized(0.9F, 1.4F));
	public static final EntityType<HautFourneau> HAUT_FOURNEAU = type("haut_fourneau", EntityType.Builder.<HautFourneau>of(HautFourneau::new, MobCategory.MONSTER).sized(1.9F, 4.2F));

	public static final EntityType<Cabotin> CABOTIN = type("cabotin", EntityType.Builder.<Cabotin>of(Cabotin::new, MobCategory.MONSTER).sized(0.8F, 1.7F));
	public static final EntityType<PorteFanfare> PORTE_FANFARE = type("porte_fanfare", EntityType.Builder.<PorteFanfare>of(PorteFanfare::new, MobCategory.MONSTER).sized(1, 1.9F));
	public static final EntityType<TaureauFinale> TAUREAU_FINALE = type("taureau_finale", EntityType.Builder.<TaureauFinale>of(TaureauFinale::new, MobCategory.MONSTER).sized(2.4F, 2.7F));

	public static final EntityType<MarcheMur> MARCHE_MUR = type("marche_mur", EntityType.Builder.<MarcheMur>of(MarcheMur::new, MobCategory.MONSTER).sized(1.1F, 0.9F));
	public static final EntityType<BelierDeTuf> BELIER_DE_TUF = type("belier_de_tuf", EntityType.Builder.<BelierDeTuf>of(BelierDeTuf::new, MobCategory.MONSTER).sized(1.1F, 1.4F));
	public static final EntityType<PorteQuiMarche> PORTE_QUI_MARCHE = type("porte_qui_marche", EntityType.Builder.<PorteQuiMarche>of(PorteQuiMarche::new, MobCategory.MONSTER).sized(2.8F, 4));

	public static final EntityType<GrimpeLierre> GRIMPE_LIERRE = type("grimpe_lierre", EntityType.Builder.<GrimpeLierre>of(GrimpeLierre::new, MobCategory.MONSTER).sized(1.1F, 1.3F));
	public static final EntityType<CerfRacine> CERF_RACINE = type("cerf_racine", EntityType.Builder.<CerfRacine>of(CerfRacine::new, MobCategory.MONSTER).sized(1.2F, 1.9F));
	public static final EntityType<VieilleSouche> VIEILLE_SOUCHE = type("vieille_souche", EntityType.Builder.<VieilleSouche>of(VieilleSouche::new, MobCategory.MONSTER).sized(2.6F, 3.4F));
	/** Elle ne vient jamais seule : sa souche la plante. */
	public static final EntityType<Racine> RACINE = type("racine", EntityType.Builder.<Racine>of(Racine::new, MobCategory.MONSTER).sized(0.9F, 1.6F));

	public static final EntityType<MeduseDeClocher> MEDUSE_DE_CLOCHER = type("meduse_de_clocher", EntityType.Builder.<MeduseDeClocher>of(MeduseDeClocher::new, MobCategory.MONSTER).sized(1.1F, 1.7F));
	public static final EntityType<PecheurDeVoix> PECHEUR_DE_VOIX = type("pecheur_de_voix", EntityType.Builder.<PecheurDeVoix>of(PecheurDeVoix::new, MobCategory.MONSTER).sized(0.8F, 1.95F));
	public static final EntityType<MareeDebout> MAREE_DEBOUT = type("maree_debout", EntityType.Builder.<MareeDebout>of(MareeDebout::new, MobCategory.MONSTER).sized(2.6F, 4));

	public static final EntityType<Volevent> VOLEVENT = type("volevent", EntityType.Builder.<Volevent>of(Volevent::new, MobCategory.MONSTER).sized(1, 1.4F));
	public static final EntityType<CoupeCorde> COUPE_CORDE = type("coupe_corde", EntityType.Builder.<CoupeCorde>of(CoupeCorde::new, MobCategory.MONSTER).sized(1.1F, 1.5F));
	public static final EntityType<RocDesIles> ROC_DES_ILES = type("roc_des_iles", EntityType.Builder.<RocDesIles>of(RocDesIles::new, MobCategory.MONSTER).sized(3, 3.2F));

	public static final EntityType<Lanternier> LANTERNIER = type("lanternier", EntityType.Builder.<Lanternier>of(Lanternier::new, MobCategory.MONSTER).sized(0.9F, 2.3F));
	public static final EntityType<DortSousNeige> DORT_SOUS_NEIGE = type("dort_sous_neige", EntityType.Builder.<DortSousNeige>of(DortSousNeige::new, MobCategory.MONSTER).sized(1.5F, 2.2F));
	public static final EntityType<VeuveDeGlace> VEUVE_DE_GLACE = type("veuve_de_glace", EntityType.Builder.<VeuveDeGlace>of(VeuveDeGlace::new, MobCategory.MONSTER).sized(2.2F, 4.4F));
	/** Il ne vient jamais seul : sa veuve le plante. */
	public static final EntityType<Cierge> CIERGE = type("cierge", EntityType.Builder.<Cierge>of(Cierge::new, MobCategory.MONSTER).sized(0.9F, 1.7F));

	public static final EntityType<ScarabeeMiroir> SCARABEE_MIROIR = type("scarabee_miroir", EntityType.Builder.<ScarabeeMiroir>of(ScarabeeMiroir::new, MobCategory.MONSTER).sized(1.2F, 1.3F));
	public static final EntityType<OeilErrant> OEIL_ERRANT = type("oeil_errant", EntityType.Builder.<OeilErrant>of(OeilErrant::new, MobCategory.MONSTER).sized(1.1F, 1.2F).eyeHeight(0.6F));
	public static final EntityType<SphinxAveugle> SPHINX_AVEUGLE = type("sphinx_aveugle", EntityType.Builder.<SphinxAveugle>of(SphinxAveugle::new, MobCategory.MONSTER).sized(2.6F, 3.4F));

	public static final EntityType<MainPerdue> MAIN_PERDUE = type("main_perdue", EntityType.Builder.<MainPerdue>of(MainPerdue::new, MobCategory.MONSTER).sized(1.6F, 1.3F));
	public static final EntityType<PorteChaines> PORTE_CHAINES = type("porte_chaines", EntityType.Builder.<PorteChaines>of(PorteChaines::new, MobCategory.MONSTER).sized(1.1F, 2.4F));
	public static final EntityType<Orphelin> ORPHELIN = type("orphelin", EntityType.Builder.<Orphelin>of(Orphelin::new, MobCategory.MONSTER).sized(3, 9.8F));
	/** Il ne vient jamais seul : c'est la balle de l'Orphelin. */
	public static final EntityType<Rocher> ROCHER = type("rocher", EntityType.Builder.<Rocher>of(Rocher::new, MobCategory.MONSTER).sized(1.8F, 1.8F));

	public static final EntityType<FeuilleFolle> FEUILLE_FOLLE = type("feuille_folle", EntityType.Builder.<FeuilleFolle>of(FeuilleFolle::new, MobCategory.MONSTER).sized(1.1F, 1.8F));
	public static final EntityType<Correcteur> CORRECTEUR = type("correcteur", EntityType.Builder.<Correcteur>of(Correcteur::new, MobCategory.MONSTER).sized(0.9F, 1.9F));
	public static final EntityType<ChapitreManquant> CHAPITRE_MANQUANT = type("chapitre_manquant", EntityType.Builder.<ChapitreManquant>of(ChapitreManquant::new, MobCategory.MONSTER).sized(2.4F, 3.8F));

	public static final EntityType<CasqueVide> CASQUE_VIDE = type("casque_vide", EntityType.Builder.<CasqueVide>of(CasqueVide::new, MobCategory.MONSTER).sized(1.2F, 2.1F));
	public static final EntityType<GueuleDeTranchee> GUEULE_DE_TRANCHEE = type("gueule_de_tranchee", EntityType.Builder.<GueuleDeTranchee>of(GueuleDeTranchee::new, MobCategory.MONSTER).sized(1.8F, 1.6F));
	public static final EntityType<CanonSourd> CANON_SOURD = type("canon_sourd", EntityType.Builder.<CanonSourd>of(CanonSourd::new, MobCategory.MONSTER).sized(2.4F, 3.6F));
	/** Il ne vient jamais seul : le Canon sourd le tire. */
	public static final EntityType<Boulet> BOULET = type("boulet", EntityType.Builder.<Boulet>of(Boulet::new, MobCategory.MONSTER).sized(1.6F, 1.6F));

	public static final EntityType<SansVisage> SANS_VISAGE = type("sans_visage", EntityType.Builder.<SansVisage>of(SansVisage::new, MobCategory.MONSTER).sized(0.8F, 2.5F));
	public static final EntityType<BrumeOubli> BRUME_OUBLI = type("brume_oubli", EntityType.Builder.<BrumeOubli>of(BrumeOubli::new, MobCategory.MONSTER).sized(1.6F, 1.5F));
	public static final EntityType<GrandBlanc> GRAND_BLANC = type("grand_blanc", EntityType.Builder.<GrandBlanc>of(GrandBlanc::new, MobCategory.MONSTER).sized(2.2F, 3.9F));

	/** Le pays d'un monde : où ses monstres viennent, les deux communs, le grand, et ce qu'on entend quand le grand arrive. */
	private record Land(BiPredicate<ServerLevel, BlockPos> where, EntityType<? extends WorldCreature> first, EntityType<? extends WorldCreature> second,
			EntityType<? extends MiniBoss> great, SoundEvent call, float pitch) {
	}

	private static final List<Land> LANDS = List.of(
		new Land((l, p) -> p.getY() < 0 && lavaNear(l, p), SCORION, SOUFFLEUR, HAUT_FOURNEAU, SoundEvents.ANVIL_LAND, 0.4F),
		new Land((l, p) -> p.getY() > 50 && l.canSeeSky(p) && WorldLands.feast(l.getBiome(p)), CABOTIN, PORTE_FANFARE, TAUREAU_FINALE, SoundEvents.RAVAGER_ROAR, 0.6F),
		new Land((l, p) -> p.getY() > 60 && l.canSeeSky(p) && WorldLands.wall(l.getBiome(p)), MARCHE_MUR, BELIER_DE_TUF, PORTE_QUI_MARCHE, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 0.4F),
		new Land((l, p) -> p.getY() > 55 && l.getBrightness(LightLayer.SKY, p) > 3 && WorldLands.sap(l.getBiome(p)), GRIMPE_LIERRE, CERF_RACINE, VIEILLE_SOUCHE, SoundEvents.CREAKING_ACTIVATE, 0.4F),
		new Land((l, p) -> p.getY() > 45 && l.getBrightness(LightLayer.SKY, p) > 3 && WorldLands.shore(l.getBiome(p)), MEDUSE_DE_CLOCHER, PECHEUR_DE_VOIX, MAREE_DEBOUT, SoundEvents.ELDER_GUARDIAN_CURSE, 0.5F),
		new Land((l, p) -> p.getY() > 75 && l.canSeeSky(p) && WorldLands.wind(l.getBiome(p)), VOLEVENT, COUPE_CORDE, ROC_DES_ILES, SoundEvents.PHANTOM_AMBIENT, 0.3F),
		new Land((l, p) -> p.getY() > 50 && l.getBrightness(LightLayer.SKY, p) > 3 && WorldLands.vigil(l.getBiome(p)), LANTERNIER, DORT_SOUS_NEIGE, VEUVE_DE_GLACE, SoundEvents.PLAYER_HURT_FREEZE, 0.4F),
		new Land((l, p) -> p.getY() > 50 && l.canSeeSky(p) && WorldLands.noon(l.getBiome(p)), SCARABEE_MIROIR, OEIL_ERRANT, SPHINX_AVEUGLE, SoundEvents.CAMEL_AMBIENT, 0.4F),
		new Land((l, p) -> p.getY() > 60 && l.canSeeSky(p) && WorldLands.giant(l.getBiome(p)), MAIN_PERDUE, PORTE_CHAINES, ORPHELIN, SoundEvents.VILLAGER_HURT, 0.35F),
		new Land((l, p) -> p.getY() > 50 && l.getBrightness(LightLayer.SKY, p) > 3 && WorldLands.ink(l.getBiome(p)), FEUILLE_FOLLE, CORRECTEUR, CHAPITRE_MANQUANT, SoundEvents.WARDEN_AMBIENT, 0.6F),
		new Land((l, p) -> p.getY() > 50 && l.canSeeSky(p) && WorldLands.cinder(l.getBiome(p)), CASQUE_VIDE, GUEULE_DE_TRANCHEE, CANON_SOURD, SoundEvents.GENERIC_EXPLODE.value(), 0.3F),
		new Land((l, p) -> p.getY() < 50 && geodeNear(l, p), SANS_VISAGE, BRUME_OUBLI, GRAND_BLANC, SoundEvents.AMETHYST_BLOCK_CHIME, 0.4F));

	/** Régions qui ont déjà eu leur petit boss aujourd'hui. */
	private static final Set<Region> SEEN = new HashSet<>();
	private static long day = -1;

	private record Region(Land land, long at) {
	}

	private CreatureSpawns() {
	}

	private static <T extends WorldCreature> EntityType<T> type(String id, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Arcanum.id(id));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.fireImmune().clientTrackingRange(8).build(key));
	}

	/** Déclare les monstres et la crue. */
	public static void init() {
		FabricDefaultAttributeRegistry.register(SCORION, Scorion.attributes());
		FabricDefaultAttributeRegistry.register(SOUFFLEUR, Souffleur.attributes());
		FabricDefaultAttributeRegistry.register(HAUT_FOURNEAU, HautFourneau.attributes());
		FabricDefaultAttributeRegistry.register(CABOTIN, Cabotin.attributes());
		FabricDefaultAttributeRegistry.register(PORTE_FANFARE, PorteFanfare.attributes());
		FabricDefaultAttributeRegistry.register(TAUREAU_FINALE, TaureauFinale.attributes());
		FabricDefaultAttributeRegistry.register(MARCHE_MUR, MarcheMur.attributes());
		FabricDefaultAttributeRegistry.register(BELIER_DE_TUF, BelierDeTuf.attributes());
		FabricDefaultAttributeRegistry.register(PORTE_QUI_MARCHE, PorteQuiMarche.attributes());
		FabricDefaultAttributeRegistry.register(GRIMPE_LIERRE, GrimpeLierre.attributes());
		FabricDefaultAttributeRegistry.register(CERF_RACINE, CerfRacine.attributes());
		FabricDefaultAttributeRegistry.register(VIEILLE_SOUCHE, VieilleSouche.attributes());
		FabricDefaultAttributeRegistry.register(RACINE, Racine.attributes());
		FabricDefaultAttributeRegistry.register(MEDUSE_DE_CLOCHER, MeduseDeClocher.attributes());
		FabricDefaultAttributeRegistry.register(PECHEUR_DE_VOIX, PecheurDeVoix.attributes());
		FabricDefaultAttributeRegistry.register(MAREE_DEBOUT, MareeDebout.attributes());
		FabricDefaultAttributeRegistry.register(VOLEVENT, Volevent.attributes());
		FabricDefaultAttributeRegistry.register(COUPE_CORDE, CoupeCorde.attributes());
		FabricDefaultAttributeRegistry.register(ROC_DES_ILES, RocDesIles.attributes());
		FabricDefaultAttributeRegistry.register(LANTERNIER, Lanternier.attributes());
		FabricDefaultAttributeRegistry.register(DORT_SOUS_NEIGE, DortSousNeige.attributes());
		FabricDefaultAttributeRegistry.register(VEUVE_DE_GLACE, VeuveDeGlace.attributes());
		FabricDefaultAttributeRegistry.register(CIERGE, Cierge.attributes());
		FabricDefaultAttributeRegistry.register(SCARABEE_MIROIR, ScarabeeMiroir.attributes());
		FabricDefaultAttributeRegistry.register(OEIL_ERRANT, OeilErrant.attributes());
		FabricDefaultAttributeRegistry.register(SPHINX_AVEUGLE, SphinxAveugle.attributes());
		FabricDefaultAttributeRegistry.register(MAIN_PERDUE, MainPerdue.attributes());
		FabricDefaultAttributeRegistry.register(PORTE_CHAINES, PorteChaines.attributes());
		FabricDefaultAttributeRegistry.register(ORPHELIN, Orphelin.attributes());
		FabricDefaultAttributeRegistry.register(ROCHER, Rocher.attributes());
		FabricDefaultAttributeRegistry.register(FEUILLE_FOLLE, FeuilleFolle.attributes());
		FabricDefaultAttributeRegistry.register(CORRECTEUR, Correcteur.attributes());
		FabricDefaultAttributeRegistry.register(CHAPITRE_MANQUANT, ChapitreManquant.attributes());
		FabricDefaultAttributeRegistry.register(CASQUE_VIDE, CasqueVide.attributes());
		FabricDefaultAttributeRegistry.register(GUEULE_DE_TRANCHEE, GueuleDeTranchee.attributes());
		FabricDefaultAttributeRegistry.register(CANON_SOURD, CanonSourd.attributes());
		FabricDefaultAttributeRegistry.register(BOULET, Boulet.attributes());
		FabricDefaultAttributeRegistry.register(SANS_VISAGE, SansVisage.attributes());
		FabricDefaultAttributeRegistry.register(BRUME_OUBLI, BrumeOubli.attributes());
		FabricDefaultAttributeRegistry.register(GRAND_BLANC, GrandBlanc.attributes());
		Flood.init();
		FloodNight.init();
	}

	/** Tous les monstres des mondes, trois par monde ; la racine n'y est pas, elle fait partie de sa souche. */
	public static List<EntityType<? extends WorldCreature>> all() {
		return List.of(SCORION, SOUFFLEUR, HAUT_FOURNEAU, CABOTIN, PORTE_FANFARE, TAUREAU_FINALE, MARCHE_MUR, BELIER_DE_TUF, PORTE_QUI_MARCHE, GRIMPE_LIERRE, CERF_RACINE, VIEILLE_SOUCHE,
			MEDUSE_DE_CLOCHER, PECHEUR_DE_VOIX, MAREE_DEBOUT,
			VOLEVENT, COUPE_CORDE, ROC_DES_ILES,
			LANTERNIER, DORT_SOUS_NEIGE, VEUVE_DE_GLACE,
			SCARABEE_MIROIR, OEIL_ERRANT, SPHINX_AVEUGLE,
			MAIN_PERDUE, PORTE_CHAINES, ORPHELIN,
			FEUILLE_FOLLE, CORRECTEUR, CHAPITRE_MANQUANT,
			CASQUE_VIDE, GUEULE_DE_TRANCHEE, CANON_SOURD,
			SANS_VISAGE, BRUME_OUBLI, GRAND_BLANC);
	}

	/** Les mondes, dans l'ordre de {@link #LANDS}. */
	private static final List<String> WORLDS = List.of("braseane", "liesse", "murval", "seve", "ondelune", "brises", "blancveille", "midi", "colossie", "marge", "cendreval", "nom");

	/** Les deux monstres ordinaires de ce monde ; aucun si le monde n'existe pas. */
	public static List<EntityType<? extends WorldCreature>> commons(String world) {
		int i = WORLDS.indexOf(world);
		return i < 0 ? List.of() : List.of(LANDS.get(i).first, LANDS.get(i).second);
	}

	/** Est-ce le petit boss d'un monde ? */
	static boolean great(EntityType<?> type) {
		return LANDS.stream().anyMatch(land -> land.great == type);
	}

	/** Un monstre du jeu vient d'apparaître ici : un monstre d'un monde vient-il avec lui ? */
	static void beside(Mob mob, ServerLevel level) {
		BlockPos p = mob.blockPosition();
		boolean common = mob.getRandom().nextFloat() < COMMON;
		int from = mob.getRandom().nextInt(LANDS.size()); // deux mondes se partagent les montagnes : aucun ne passe toujours le premier
		for (int i = 0; i < LANDS.size(); i++) {
			Land land = LANDS.get((from + i) % LANDS.size());
			boolean great = hasDay(level, p, land);
			if (!common && !great || !land.where.test(level, p)) {
				continue; // le plus souvent, rien à chercher dans le terrain
			}
			if (great && place(land.great, mob, level)) {
				SEEN.add(new Region(land, region(p)));
				level.playSound(null, p, SoundEvents.BELL_RESONATE, SoundSource.HOSTILE, 6, 0.5F);
				level.playSound(null, p, land.call, SoundSource.HOSTILE, 6, land.pitch);
			} else if (common) {
				place(mob.getRandom().nextBoolean() ? land.first : land.second, mob, level);
			}
			return;
		}
	}

	private static long region(BlockPos p) {
		return (long) Math.floorDiv(p.getX(), REGION) << 32 | Math.floorDiv(p.getZ(), REGION) & 0xFFFFFFFFL;
	}

	/** Est-ce le jour du petit boss dans cette région, et n'est-il pas encore venu ? Le même jour pour tous, à graine égale. */
	private static boolean hasDay(ServerLevel level, BlockPos p, Land land) {
		long today = level.getGameTime() / 24000;
		if (today != day) {
			day = today;
			SEEN.clear();
		}
		long region = region(p);
		return Math.floorMod((level.getSeed() + LANDS.indexOf(land) * 7919L ^ region * 0x9E3779B97F4A7C15L ^ today * 0xC2B2AE3D27D4EB4FL) >>> 20, DAYS) == 0 && !SEEN.contains(new Region(land, region))
			&& level.getEntities(land.great, e -> region(e.blockPosition()) == region).isEmpty();
	}

	/** Y a-t-il de la lave tout près ? Une colonne sur deux suffit : la lave s'étale. */
	static boolean lavaNear(ServerLevel level, BlockPos p) {
		BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
		for (int y = -4; y <= 2; y++) {
			for (int x = -LAVA; x <= LAVA; x += 2) {
				for (int z = -LAVA; z <= LAVA; z += 2) {
					if (level.isLoaded(at.setWithOffset(p, x, y, z)) && level.getBlockState(at).is(Blocks.LAVA)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	/** Y a-t-il une géode d'améthyste tout près ? Sa coque de basalte lisse est large de douze blocs : un point sur quatre la trouve. */
	static boolean geodeNear(ServerLevel level, BlockPos p) {
		BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
		for (int x = -GEODE; x <= GEODE; x += 4) {
			for (int z = -GEODE; z <= GEODE; z += 4) {
				if (!level.isLoaded(at.setWithOffset(p, x, 0, z))) {
					continue;
				}
				for (int y = -GEODE; y <= GEODE; y += 2) {
					var state = level.getBlockState(at.setWithOffset(p, x, y, z));
					if (state.is(Blocks.SMOOTH_BASALT) || state.is(Blocks.AMETHYST_BLOCK)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	/** Pose cette créature à quelques blocs, s'il y a la place. */
	private static boolean place(EntityType<? extends WorldCreature> type, Mob mob, ServerLevel level) {
		if (mob.isInWater()) { // en mer, seule la Méduse vient : elle flotte juste au-dessus des vagues
			BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, mob.blockPosition());
			return (type == MEDUSE_DE_CLOCHER || type == PECHEUR_DE_VOIX) && level.noCollision(type.getDimensions().makeBoundingBox(Vec3.atBottomCenterOf(top.above())))
				&& MEDUSE_DE_CLOCHER.spawn(level, top.above(), EntitySpawnReason.NATURAL) != null;
		}
		for (int i = 0; i < 12; i++) {
			BlockPos p = mob.blockPosition().offset(mob.getRandom().nextInt(9) - 4, mob.getRandom().nextInt(3) - 1, mob.getRandom().nextInt(9) - 4);
			AABB box = type.getDimensions().makeBoundingBox(Vec3.atBottomCenterOf(p));
			if (level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP) && level.noCollision(box) && !level.containsAnyLiquid(box)) {
				return type.spawn(level, p, EntitySpawnReason.NATURAL) != null;
			}
		}
		return false;
	}
}
