package com.sunucu.kalkan.util;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Boat;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Shulker;
import org.bukkit.util.BoundingBox;

/** Oyuncunun etrafındaki blokları gerçek sunucu verisiyle inceleyen yardımcılar. */
public final class MoveUtil {

    private MoveUtil() {
    }

    /** Oyuncunun ayakları altında (sunucuya göre) basılabilecek bir şey var mı? */
    public static boolean isNearGround(Player player, Location at, double depth) {
        BoundingBox box = boxAt(player, at);
        BoundingBox feet = new BoundingBox(box.getMinX() - 0.3, box.getMinY() - depth, box.getMinZ() - 0.3,
                box.getMaxX() + 0.3, box.getMinY() + 0.1, box.getMaxZ() + 0.3);
        if (anyBlock(at.getWorld(), feet, MoveUtil::isSupporting)) return true;
        // Tekne / shulker gibi üstünde durulabilen varlıklar
        for (Entity e : at.getWorld().getNearbyEntities(feet.clone().expand(0.5))) {
            if (e instanceof Boat || e instanceof Shulker) return true;
        }
        return false;
    }

    /** Sıvı, tırmanılabilir blok, örümcek ağı, toz kar vb. içinde mi? (Bu durumlarda fizik farklıdır.) */
    public static boolean inSpecialMedium(Player player, Location at) {
        BoundingBox box = boxAt(player, at).expand(0.2);
        return anyBlock(at.getWorld(), box, MoveUtil::isSpecial);
    }

    public static boolean onIce(Player player, Location at) {
        BoundingBox box = boxAt(player, at);
        BoundingBox below = new BoundingBox(box.getMinX(), box.getMinY() - 1.2, box.getMinZ(),
                box.getMaxX(), box.getMinY(), box.getMaxZ());
        return anyBlock(at.getWorld(), below, b -> Tag.ICE.isTagged(b.getType()) || b.getType() == Material.BLUE_ICE);
    }

    public static boolean onBounceBlock(Player player, Location at) {
        BoundingBox box = boxAt(player, at);
        BoundingBox below = new BoundingBox(box.getMinX() - 0.3, box.getMinY() - 1.5, box.getMinZ() - 0.3,
                box.getMaxX() + 0.3, box.getMinY() + 0.2, box.getMaxZ() + 0.3);
        return anyBlock(at.getWorld(), below, b -> {
            Material m = b.getType();
            return m == Material.SLIME_BLOCK || m == Material.HONEY_BLOCK || Tag.BEDS.isTagged(m)
                    || m == Material.PISTON_HEAD || m == Material.MOVING_PISTON || m == Material.SOUL_SAND;
        });
    }

    /** Kafanın üstünde blok varsa (zıplama tavana çarpar, hız artar) */
    public static boolean blockAbove(Player player, Location at) {
        BoundingBox box = boxAt(player, at);
        BoundingBox above = new BoundingBox(box.getMinX(), box.getMaxY(), box.getMinZ(),
                box.getMaxX(), box.getMaxY() + 0.6, box.getMaxZ());
        return anyBlock(at.getWorld(), above, b -> !b.isPassable());
    }

    private static BoundingBox boxAt(Player player, Location at) {
        double halfWidth = player.getWidth() / 2.0;
        return new BoundingBox(at.getX() - halfWidth, at.getY(), at.getZ() - halfWidth,
                at.getX() + halfWidth, at.getY() + player.getHeight(), at.getZ() + halfWidth);
    }

    private static boolean isSupporting(Block block) {
        Material m = block.getType();
        if (m.isAir()) return false;
        if (!block.isPassable()) return true;
        return block.isLiquid() || isSpecial(block) || m == Material.LILY_PAD || m == Material.SNOW
                || Tag.CARPETS.isTagged(m);
    }

    private static boolean isSpecial(Block block) {
        Material m = block.getType();
        return block.isLiquid() || Tag.CLIMBABLE.isTagged(m) || m == Material.COBWEB || m == Material.POWDER_SNOW
                || m == Material.SCAFFOLDING || m == Material.BUBBLE_COLUMN || m == Material.SWEET_BERRY_BUSH
                || m == Material.HONEY_BLOCK || m == Material.KELP || m == Material.KELP_PLANT
                || m == Material.SEAGRASS || m == Material.TALL_SEAGRASS
                || (block.getBlockData() instanceof org.bukkit.block.data.Waterlogged w && w.isWaterlogged());
    }

    private interface BlockTest {
        boolean test(Block block);
    }

    private static boolean anyBlock(World world, BoundingBox box, BlockTest test) {
        int minX = (int) Math.floor(box.getMinX());
        int minY = (int) Math.floor(box.getMinY());
        int minZ = (int) Math.floor(box.getMinZ());
        int maxX = (int) Math.floor(box.getMaxX());
        int maxY = (int) Math.floor(box.getMaxY());
        int maxZ = (int) Math.floor(box.getMaxZ());
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    if (!world.isChunkLoaded(x >> 4, z >> 4)) return true; // yüklenmemiş chunk: şüpheyi oyuncu lehine
                    if (test.test(world.getBlockAt(x, y, z))) return true;
                }
            }
        }
        return false;
    }
}
