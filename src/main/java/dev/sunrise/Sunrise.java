package dev.sunrise;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.border.*;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityTravelToDimensionEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;

import static net.minecraft.commands.Commands.literal;
import static dev.sunrise.Config.*;
import static dev.sunrise.ScanJob.State.*;

@Mod("sunrise_core")
public final class Sunrise {
    private final Path dir = FMLPaths.CONFIGDIR.get().resolve("sunrise_core");
    private Gates gates = Config.defaults();
    private Scan scan;
    private ScanJob job;
    private ExecutorService worker;
    private final Map<UUID, Notice> notices = new HashMap<>();
    private final Set<UUID> attempted = new HashSet<>();
    private record Notice(String text, long time) {}

    public Sunrise() {
        if (FMLEnvironment.dist == Dist.DEDICATED_SERVER) {
            MinecraftForge.EVENT_BUS.register(this);
            MinecraftForge.EVENT_BUS.register(new ServerRules(dir));
            MinecraftForge.EVENT_BUS.register(new Rewards(dir));
        }
    }

    @SubscribeEvent public void start(ServerStartingEvent event) {
        worker = Executors.newSingleThreadExecutor(r -> {
            Thread thread = new Thread(r, "sunrise-region-reader");
            thread.setDaemon(true);
            return thread;
        });
        gates = Config.defaults();
        scan = null;
        job = null;
        try { gates = Config.gates(dir); }
        catch (IOException e) { LogUtils.getLogger().error("SUNRISE gates configuration failed. Using closed defaults."); }
        try { scan = loadScan(event.getServer()); }
        catch (IOException e) { LogUtils.getLogger().error("SUNRISE scan configuration failed. Use /sunrise scan reload."); }
    }

    @SubscribeEvent public void stop(ServerStoppingEvent event) {
        if (job != null) job.control(CANCELLING);
        if (worker != null) worker.shutdownNow();
        notices.clear();
        attempted.clear();
    }

    private void notifyPlayer(ServerPlayer player, String message) {
        long now = System.nanoTime();
        Notice previous = notices.get(player.getUUID());
        if (previous != null && previous.text.equals(message) && now - previous.time < 5_000_000_000L) return;
        player.sendSystemMessage(Component.literal(message));
        notices.put(player.getUUID(), new Notice(message, now));
    }

    @SubscribeEvent public void travel(EntityTravelToDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.level().dimension().equals(event.getDimension())) return;
        String id = event.getDimension().location().toString();
        Gate closed = gates.blocked(id, Instant.now());
        if (closed != null) {
            event.setCanceled(true);
            notifyPlayer(p, id + " 진입 제한 · " + closed.reason(gates.zone()));
        }
    }

    @SubscribeEvent public void respawn(PlayerEvent.PlayerRespawnEvent event) {
        attempted.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent public void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        notices.remove(event.getEntity().getUUID());
        attempted.remove(event.getEntity().getUUID());
    }

    // Covers login, respawn and players already present when a gate closes.
    @SubscribeEvent public void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.getServer().getTickCount() % 10 != 0) return;
        MinecraftServer server = event.getServer();
        Instant now = Instant.now();
        for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) {
            Gate closed = gates.blocked(p.level().dimension().location().toString(), now);
            if (closed == null) {
                attempted.remove(p.getUUID());
            } else if (p.isAlive() && !p.isRemoved() && !attempted.contains(p.getUUID())) {
                attempted.add(p.getUUID());
                returnToSpawn(p, server.overworld(), closed);
            }
        }
    }

    private void returnToSpawn(ServerPlayer p, ServerLevel world, Gate closed) {
        BlockPos spawn = world.getSharedSpawnPos();
        for (int radius = 0; radius <= 8; radius++) {
            for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                BlockPos column = spawn.offset(dx, 0, dz);
                if (!world.getWorldBorder().isWithinBounds(column) || !world.hasChunkAt(column)) continue;
                BlockPos pos = world.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
                var floor = world.getBlockState(pos.below());
                if (pos.getY() + 1 >= world.getMaxBuildHeight() || !world.isEmptyBlock(pos)
                    || !world.isEmptyBlock(pos.above()) || !floor.isFaceSturdy(world, pos.below(), Direction.UP)
                    || !floor.getFluidState().isEmpty() || floor.is(Blocks.MAGMA_BLOCK)
                    || floor.is(Blocks.CACTUS) || floor.is(Blocks.CAMPFIRE) || floor.is(Blocks.SOUL_CAMPFIRE)) continue;
                p.stopRiding();
                p.teleportTo(world, pos.getX() + .5, pos.getY(), pos.getZ() + .5, p.getYRot(), 0);
                if (p.level() == world) {
                    p.fallDistance = 0;
                    p.setDeltaMovement(0, 0, 0);
                    notifyPlayer(p, "오버월드 복귀 · " + closed.reason(gates.zone()));
                    return;
                }
                notifyPlayer(p, "복귀 이동이 취소되었습니다. 운영자에게 문의하세요.");
                return;
            }
        }
        notifyPlayer(p, "안전한 복귀 지점이 없습니다. 차원 이탈은 허용됩니다. 운영자에게 문의하세요.");
    }

    @FunctionalInterface private interface Action { String run(MinecraftServer server) throws IOException; }

    private LiteralArgumentBuilder<CommandSourceStack> command(String name, Action action) {
        return literal(name).executes(ctx -> {
            CommandSourceStack source = ctx.getSource();
            try {
                String message = action.run(source.getServer());
                source.sendSuccess(() -> Component.literal(message), false);
                return 1;
            } catch (IOException | IllegalArgumentException e) {
                source.sendFailure(Component.literal("SUNRISE · " + e.getMessage()));
                return 0;
            }
        });
    }

    @SubscribeEvent public void commands(RegisterCommandsEvent event) {
        var gate = literal("gate").then(command("status", s -> gateStatus()))
            .then(command("reload", s -> {
                gates = Config.gates(dir);
                return gateStatus();
            }));
        for (Mode mode : Mode.values()) {
            var operation = literal(switch (mode) {
                case AUTO -> "auto"; case OPEN -> "open"; case CLOSED -> "close";
            });
            for (String id : GATES) {
                operation.then(command(id.substring("minecraft:the_".length()), s -> {
                    gates = gates.change(dir, id, mode);
                    return gateStatus();
                }));
            }
            gate.then(operation);
        }
        var inspection = literal("scan")
            .then(command("reload", s -> {
                idle();
                scan = loadScan(s);
                job = null;
                return "scan enabled=" + scan.enabled();
            }))
            .then(command("start", this::begin))
            .then(command("status", s -> job == null ? "idle enabled=" + (scan != null && scan.enabled()) : job.status()))
            .then(command("pause", s -> control(PAUSED)))
            .then(command("resume", s -> control(RUNNING)))
            .then(command("cancel", s -> control(CANCELLING)));
        event.getDispatcher().register(literal("sunrise").requires(s -> s.hasPermission(3))
            .then(gate).then(inspection)
            .then(literal("rewards").then(command("status", s -> Rewards.status())))
            .then(literal("rules").then(command("status", s -> ServerRules.status()))));
    }

    private String gateStatus() {
        Instant now = Instant.now();
        StringBuilder result = new StringBuilder("enabled=" + gates.enabled() + " zone=" + gates.zone());
        gates.rules().forEach((id, rule) -> result.append("\n").append(id).append(" ").append(rule.mode())
            .append(" ").append(gates.blocked(id, now) == null ? "개방" : rule.reason(gates.zone()))
            .append(" schedule=").append(rule.at().map(t -> t.atZone(gates.zone()).toString()).orElse("-")));
        return result.toString();
    }

    private String control(ScanJob.State state) throws IOException {
        if (job == null || !job.control(state)) throw new IOException("현재 상태에서 실행 불가");
        return job.status();
    }

    private void idle() throws IOException {
        if (job != null && job.active()) throw new IOException("진행 중인 검사를 먼저 취소하세요.");
    }

    private ServerLevel level(MinecraftServer server, Scan cfg) throws IOException {
        var key = ResourceKey.create(Registries.DIMENSION, ResourceLocation.tryParse(cfg.dimension()));
        ServerLevel world = server.getLevel(key);
        if (world == null) throw new IOException("scan.properties [dimension]");
        return world;
    }

    private Scan loadScan(MinecraftServer server) throws IOException {
        Scan next = Config.scan(dir);
        if (next.enabled()) level(server, next);
        return next;
    }

    private String begin(MinecraftServer server) throws IOException {
        idle();
        if (scan == null || !scan.enabled()) throw new IOException("scan 비활성 · 설정 확인 후 reload");
        ServerLevel world = level(server, scan);
        WorldBorder border = world.getWorldBorder();
        if (border.getStatus() != BorderStatus.STATIONARY) throw new IOException("경계 이동 중");
        var area = Inspection.Area.clipped(scan, border.getMinX(), border.getMinZ(),
            border.getMaxX(), border.getMaxZ(), world.getMinBuildHeight(), world.getMaxBuildHeight());
        Set<String> unknown = new HashSet<>();
        for (String target : scan.targets().keySet()) {
            ResourceLocation id = ResourceLocation.tryParse(target.substring(target.indexOf('.') + 1));
            Registry<?> registry = target.startsWith("biome.")
                ? world.registryAccess().registryOrThrow(Registries.BIOME)
                : world.registryAccess().registryOrThrow(Registries.STRUCTURE);
            if (!registry.containsKey(id)) unknown.add(target);
        }
        Path root = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        Path region = DimensionType.getStorageFolder(world.dimension(), root).resolve("region");
        String identity = "world=" + root + " seed=" + world.getSeed() + " border="
            + border.getMinX() + "," + border.getMinZ() + " .. " + border.getMaxX() + "," + border.getMaxZ();
        job = new ScanJob(scan, area, region, dir.resolve("reports"), unknown, identity);
        worker.execute(job);
        return job.status();
    }
}
