package org.brahypno.noonworld.bounds;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import qouteall.imm_ptl.core.api.PortalAPI;
import qouteall.imm_ptl.core.platform_specific.IPRegistry;
import qouteall.imm_ptl.core.portal.Portal;
import qouteall.q_misc_util.my_util.DQuaternion;

/** Loaded only with the optional Immersive Portals Forge mod. */
final class ImmersiveRoad {
    private ImmersiveRoad() {}

    static RoadPassage bridge(ServerLevel from, BlockPos a, Direction direction, ServerLevel to, BlockPos b) {
        return spawn(null, from, a, direction.getOpposite(), to, b, direction);
    }

    static RoadPassage spawn(UUID owner, ServerLevel from, BlockPos a, Direction facing,
                             ServerLevel to, BlockPos b, Direction exit) {
        Portal portal = new Portal(IPRegistry.PORTAL.get(), from);
        portal.specificPlayerId = owner;
        boolean bridge = owner == null;
        double offset = bridge ? 4.5 : 2.5;
        portal.setOriginPos(Vec3.atCenterOf(a).add(0, offset, 0));
        portal.setOrientationAndSize(Vec3.atLowerCornerOf(facing.getCounterClockWise().getNormal()),
                new Vec3(0, 1, 0), bridge ? 9 : 3, bridge ? 8 : 4);
        // The normal points back toward the approaching player. Motion exits along -normal.
        double rotation = facing.getOpposite().toYRot() - exit.toYRot();
        PortalAPI.setPortalTransformation(portal, to.dimension(), Vec3.atCenterOf(b).add(0, offset, 0),
                DQuaternion.rotationByDegrees(new Vec3(0, 1, 0), rotation), 1);
        portal.setInteractable(false);
        Portal reverse = PortalAPI.createReversePortal(portal);
        reverse.setInteractable(false);
        RoadPassage pair = new RoadPassage(portal, reverse, a, b, from.getGameTime() + 1200);
        portal.addTag(RoadPassage.TAG);
        reverse.addTag(RoadPassage.TAG);
        try {
            if (from.addFreshEntity(portal) && to.addFreshEntity(reverse)) return pair;
        } catch (RuntimeException | LinkageError e) {
            pair.close();
            throw e;
        }
        pair.close();
        return null;
    }
}
