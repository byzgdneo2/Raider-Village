package com.raidervillage;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

public class RaiderVillageData extends SavedData {
	public record Village(BlockPos center, int radius, List<UUID> garrison, List<BlockPos> markers) {
		public boolean contains(BlockPos pos) {
			int dx = pos.getX() - this.center.getX();
			int dz = pos.getZ() - this.center.getZ();
			return dx * dx + dz * dz <= this.radius * this.radius;
		}
	}

	private static final Codec<Village> VILLAGE_CODEC = RecordCodecBuilder.create(instance -> instance.group(
			BlockPos.CODEC.fieldOf("center").forGetter(Village::center),
			Codec.INT.fieldOf("radius").forGetter(Village::radius),
			UUIDUtil.CODEC.listOf().fieldOf("garrison").forGetter(Village::garrison),
			BlockPos.CODEC.listOf().fieldOf("markers").forGetter(Village::markers)
	).apply(instance, Village::new));

	public static final Codec<RaiderVillageData> CODEC = VILLAGE_CODEC.listOf()
			.xmap(RaiderVillageData::new, RaiderVillageData::villages);

	public static final SavedDataType<RaiderVillageData> TYPE = new SavedDataType<>(
			RaiderVillage.id("raider_villages"), RaiderVillageData::new, CODEC, DataFixTypes.LEVEL);

	private final List<Village> villages;

	public RaiderVillageData() {
		this(List.of());
	}

	public RaiderVillageData(List<Village> villages) {
		this.villages = new ArrayList<>(villages);
	}

	public static RaiderVillageData get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(TYPE);
	}

	public List<Village> villages() {
		return this.villages;
	}

	public boolean isOccupied(BlockPos pos) {
		for (Village village : this.villages) {
			if (village.contains(pos)) {
				return true;
			}
		}

		return false;
	}

	public void add(Village village) {
		this.villages.add(village);
		setDirty();
	}

	public void replace(Village oldVillage, Village newVillage) {
		int index = this.villages.indexOf(oldVillage);
		if (index >= 0) {
			this.villages.set(index, newVillage);
			setDirty();
		}
	}

	public void remove(Village village) {
		if (this.villages.remove(village)) {
			setDirty();
		}
	}
}
