package com.symbiote.mod.capability;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.INBTSerializable;
import net.minecraftforge.common.util.LazyOptional;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class SymbioteProvider implements ICapabilityProvider, INBTSerializable<CompoundTag> {
    public static final Capability<SymbioteData> SYMBIOTE_CAP =
        CapabilityManager.get(new CapabilityToken<>() {});

    private SymbioteData data = null;
    private final LazyOptional<SymbioteData> optional = LazyOptional.of(this::getOrCreate);

    private SymbioteData getOrCreate() {
        if (this.data == null) {
            this.data = new SymbioteData();
        }
        return this.data;
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == SYMBIOTE_CAP) {
            return optional.cast();
        }
        return LazyOptional.empty();
    }

    @Override
    public CompoundTag serializeNBT() {
        CompoundTag tag = new CompoundTag();
        getOrCreate().saveNBT(tag);
        return tag;
    }

    @Override
    public void deserializeNBT(CompoundTag nbt) {
        getOrCreate().loadNBT(nbt);
    }
}
