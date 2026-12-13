package com.raidervillage;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.raidervillage.RaiderVillageData.Village;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

public final class RaiderVillageManager {
	public static final int VILLAGE_RADIUS = (int) Math.round(Math.sqrt(Raid.VALID_RAID_RADIUS_SQR));

	private static final int MIN_GARRISON = 6;
	private static final int CHECK_INTERVAL = 20;
	private static final int MARKER_DISTANCE = 12;

	private RaiderVillageManager() {
	}

	public static void onLevelTick(ServerLevel level) {
		if (level.getGameTime() % CHECK_INTERVAL != 0) {
			return;
		}

		RaiderVillageData data = RaiderVillageData.get(level);
		for (Village village : List.copyOf(data.villages())) {
			Village updated = removeDeadRaiders(level, village);
			if (updated.garrison().isEmpty()) {
				liberate(level, data, village);
			} else if (!updated.equals(village)) {
				data.replace(village, updated);
			}
		}
	}

	public static void tryCapture(ServerLevel level, Raid raid) {
		if (!raid.isStarted() || raid.isOver() || raid.getTotalRaidersAlive() <= 0) {
			return;
		}

		// 村民死光后村庄 POI 会被释放，原版袭击会在下一个 tick 直接判负结束，
		// 所以这里必须每个 tick 都检查，不能再按固定间隔跳 tick。
		BlockPos center = raid.getCenter();
		RaiderVillageData data = RaiderVillageData.get(level);
		if (data.isOccupied(center) || hasLivingVillagers(level, center) || !isAreaLoaded(level, center)) {
			return;
		}

		capture(level, data, raid);
	}

	public static void onRaiderDeath(Raider raider) {
		if (!(raider.level() instanceof ServerLevel level)) {
			return;
		}

		RaiderVillageData data = RaiderVillageData.get(level);
		UUID id = raider.getUUID();
		for (Village village : List.copyOf(data.villages())) {
			if (!village.garrison().contains(id)) {
				continue;
			}

			List<UUID> garrison = new ArrayList<>(village.garrison());
			garrison.remove(id);
			if (garrison.isEmpty()) {
				liberate(level, data, village);
			} else {
				data.replace(village, new Village(village.center(), village.radius(), garrison, village.markers()));
			}
			return;
		}
	}

	private static void capture(ServerLevel level, RaiderVillageData data, Raid raid) {
		BlockPos center = raid.getCenter();
		List<UUID> garrison = new ArrayList<>();
		for (Raider raider : raid.getAllRaiders()) {
			if (raider.isAlive()) {
				raider.setPersistenceRequired();
				raider.setCanJoinRaid(false);
				garrison.add(raider.getUUID());
			}
		}
		raid.stop();

		while (garrison.size() < MIN_GARRISON) {
			Raider raider = spawnRaider(level, center);
			if (raider == null) {
				break;
			}
			garrison.add(raider.getUUID());
		}

		data.add(new Village(center, VILLAGE_RADIUS, garrison, placeMarkers(level, center)));
		broadcast(level, "message.raidervillage.captured");
		RaiderVillage.LOGGER.info("Village at {} has been captured by raiders", center);
	}

	private static Raider spawnRaider(ServerLevel level, BlockPos center) {
		RandomSource random = level.getRandom();
		Identifier typeId = Identifier.fromNamespaceAndPath("minecraft", random.nextInt(3) == 0 ? "vindicator" : "pillager");
		EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getValue(typeId);

		for (int attempt = 0; attempt < 16; attempt++) {
			int x = center.getX() + random.nextInt(2 * MARKER_DISTANCE + 1) - MARKER_DISTANCE;
			int z = center.getZ() + random.nextInt(2 * MARKER_DISTANCE + 1) - MARKER_DISTANCE;
			if (!level.hasChunk(x >> 4, z >> 4)) {
				continue;
			}

			Entity entity = type.create(level, EntitySpawnReason.MOB_SUMMONED);
			if (!(entity instanceof Raider raider)) {
				return null;
			}

			raider.setPos(x + 0.5, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z + 0.5);
			raider.setPersistenceRequired();
			raider.setCanJoinRaid(false);
			if (level.addFreshEntity(raider)) {
				return raider;
			}
		}

		return null;
	}

	private static List<BlockPos> placeMarkers(ServerLevel level, BlockPos center) {
		ItemStack banner = Raid.getOminousBannerInstance(level.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN));
		BlockState state = Block.byItem(banner.getItem()).defaultBlockState();
		List<BlockPos> placed = new ArrayList<>();

		for (BlockPos spot : List.of(center, center.north(MARKER_DISTANCE), center.east(MARKER_DISTANCE),
				center.south(MARKER_DISTANCE), center.west(MARKER_DISTANCE))) {
			if (!level.hasChunkAt(spot)) {
				continue;
			}

			BlockPos pos = new BlockPos(spot.getX(),
					level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spot.getX(), spot.getZ()), spot.getZ());
			if (!level.getBlockState(pos).isAir() || !state.canSurvive(level, pos)) {
				continue;
			}

			level.setBlock(pos, state, Block.UPDATE_ALL);
			if (level.getBlockEntity(pos) instanceof BannerBlockEntity blockEntity) {
				blockEntity.applyComponentsFromItemStack(banner);
				blockEntity.setChanged();
			}
			placed.add(pos);
		}

		return placed;
	}

	private static void liberate(ServerLevel level, RaiderVillageData data, Village village) {
		for (BlockPos marker : village.markers()) {
			if (level.hasChunkAt(marker) && level.getBlockState(marker).getBlock() instanceof BannerBlock) {
				level.removeBlock(marker, false);
			}
		}

		data.remove(village);
		broadcast(level, "message.raidervillage.liberated");
		RaiderVillage.LOGGER.info("Village at {} has been liberated", village.center());
	}

	private static Village removeDeadRaiders(ServerLevel level, Village village) {
		List<UUID> garrison = new ArrayList<>(village.garrison());
		garrison.removeIf(id -> {
			Entity entity = level.getEntity(id);
			return entity != null && !entity.isAlive();
		});

		return garrison.size() == village.garrison().size()
				? village
				: new Village(village.center(), village.radius(), garrison, village.markers());
	}

	private static boolean hasLivingVillagers(ServerLevel level, BlockPos center) {
		return !level.getEntitiesOfClass(Villager.class, new AABB(center).inflate(VILLAGE_RADIUS), Entity::isAlive).isEmpty();
	}

	private static boolean isAreaLoaded(ServerLevel level, BlockPos center) {
		int minX = (center.getX() - VILLAGE_RADIUS) >> 4;
		int maxX = (center.getX() + VILLAGE_RADIUS) >> 4;
		int minZ = (center.getZ() - VILLAGE_RADIUS) >> 4;
		int maxZ = (center.getZ() + VILLAGE_RADIUS) >> 4;
		for (int x = minX; x <= maxX; x++) {
			for (int z = minZ; z <= maxZ; z++) {
				if (!level.hasChunk(x, z)) {
					return false;
				}
			}
		}

		return true;
	}

	private static void broadcast(ServerLevel level, String key) {
		Component message = Component.translatable(key);
		for (ServerPlayer player : level.players()) {
			player.sendSystemMessage(message);
		}
	}
}
