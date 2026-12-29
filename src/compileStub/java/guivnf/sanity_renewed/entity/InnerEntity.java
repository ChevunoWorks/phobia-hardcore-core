package guivnf.sanity_renewed.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public abstract class InnerEntity extends Monster {
    protected InnerEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    public boolean isVisibleTo(Player player) {
        return false;
    }

    public boolean canBeAttackedBy(Player player) {
        return false;
    }
}
