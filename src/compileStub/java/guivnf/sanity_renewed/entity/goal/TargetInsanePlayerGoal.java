package guivnf.sanity_renewed.entity.goal;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.player.Player;

public class TargetInsanePlayerGoal extends TargetGoal {
    public TargetInsanePlayerGoal(Mob mob, boolean mustSee) {
        super(mob, mustSee);
    }

    @Override
    public boolean canUse() {
        return false;
    }

    private Player getMostInsanePlayer() {
        return null;
    }
}
