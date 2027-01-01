package net.picklejar.epos.talk;

import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.picklejar.epos.entity.Person;

public final class Conversing extends Goal {
    public static final int PRIORITY = 2;

    private final Person person;
    private Player other;

    public Conversing(Person person) {
        this.person = person;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        other = Talks.with(person);
        return other != null;
    }

    @Override
    public void start() {
        person.getNavigation().stop();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (other != null) {
            person.getLookControl().setLookAt(other, 30.0F, 30.0F);
        }
    }

    @Override
    public void stop() {
        Talks.end(person);
        other = null;
    }
}
