package com.example.client.module.world;

import com.example.client.module.Feature;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Predicate;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;

public class EnderFinder extends Feature {

    private final Setting radius = setting("Radius", 48, 8, 420);
    private final Setting timer = setting("Timer", 40, 0, 60);

    private final Setting esp = toggleSetting("ESP", true);
    private final Setting tracers = toggleSetting("Tracers", true);
    private final Setting obsidianNode = toggleSetting("Obsidian Node", false);

    private static final int MAX_TARGETS = 256;

    // Limits how much main-thread time one tick can spend copying sections.
    private static final int MAX_COPIES_PER_TICK = 200;

    // Shortest pause between scans, in ticks, even if Timer is lower.
    private static final int MIN_SCAN_DELAY = 10;

    // How often (ticks) remembered obsidian is re-checked.
    private static final int MONITOR_INTERVAL = 5;

    private static final int COLOR = 0xFFB05CFF;

    private static final ExecutorService WORKER =
            Executors.newSingleThreadExecutor(task -> {
                Thread thread = new Thread(task, "EnderFinder-Scanner");
                thread.setDaemon(true);
                thread.setPriority(Thread.MIN_PRIORITY);
                return thread;
            });

    private static volatile EnderFinder instance;
    private static boolean rendererRegistered = false;

    private volatile List<BlockPos> targets = List.of();

    // Previously detected obsidian positions.
    private final Set<BlockPos> knownObsidian = new HashSet<>();

    // Positions confirmed to have changed from obsidian to purple terracotta.
    private final Set<BlockPos> confirmedNodes = new HashSet<>();

    private volatile String result = "Ender Finder: searching...";

    private int delay;
    private int monitorDelay;
    private ClientLevel lastLevel;

    // Current scan: chunks still to copy, copied sections, background job.
    private final ArrayDeque<ChunkPos> chunkQueue = new ArrayDeque<>();
    private List<Snapshot> snapshots = new ArrayList<>();
    private Request request;
    private CompletableFuture<ScanResult> pending;

    private record Request(BlockPos center, int radius, boolean nodeMode) {}

    private record Snapshot(int minX, int minY, int minZ,
                            PalettedContainer<BlockState> states) {}

    private record ScanResult(List<BlockPos> matches, List<BlockPos> obsidian) {}

    public EnderFinder() {
        super("EnderFinder", "World");

        instance = this;

        if (!rendererRegistered) {
            rendererRegistered = true;

            LevelRenderEvents.BEFORE_GIZMOS.register(context -> {
                EnderFinder finder = instance;

                if (finder != null) {
                    finder.renderWorld();
                }
            });
        }
    }

    @Override
    public void tick(Minecraft client) {

        if (client.level == null || client.player == null) {
            reset();
            lastLevel = null;
            result = "Ender Finder: no world loaded";
            return;
        }

        // Positions from another world or dimension are meaningless here.
        if (client.level != lastLevel) {
            reset();
            lastLevel = client.level;
        }

        if (monitorDelay-- <= 0) {
            monitorDelay = MONITOR_INTERVAL - 1;
            updateObsidianConversions(client);

            if (obsidianNode.on()) {
                publishNodes(client);
            }
        }

        // Waiting for the background thread.
        if (pending != null) {
            if (pending.isDone()) {
                finishScan(client);
            }
            return;
        }

        // Still copying sections.
        if (request != null) {
            copySections(client);
            return;
        }

        if (delay-- > 0) {
            return;
        }

        startScan(client);
    }

    private void startScan(Minecraft client) {

        request = new Request(
                client.player.blockPosition().immutable(),
                radius.value,
                obsidianNode.on()
        );

        BlockPos center = request.center();
        int r = request.radius();

        int minX = SectionPos.blockToSectionCoord(center.getX() - r);
        int maxX = SectionPos.blockToSectionCoord(center.getX() + r);
        int minZ = SectionPos.blockToSectionCoord(center.getZ() - r);
        int maxZ = SectionPos.blockToSectionCoord(center.getZ() + r);

        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                chunkQueue.add(new ChunkPos(x, z));
            }
        }

        copySections(client);
    }

    // Main thread: copy only the sections whose palette could match.
    private void copySections(Minecraft client) {

        boolean nodeMode = request.nodeMode();

        Predicate<BlockState> interesting = state ->
                (!nodeMode && matches(state))
                        || state.is(Blocks.OBSIDIAN);

        int minY = request.center().getY() - request.radius();
        int maxY = request.center().getY() + request.radius();
        int copies = 0;

        while (!chunkQueue.isEmpty() && copies < MAX_COPIES_PER_TICK) {

            ChunkPos chunkPos = chunkQueue.poll();

            if (!(client.level.getChunkSource().getChunk(
                    chunkPos.x(), chunkPos.z(), ChunkStatus.FULL, false)
                    instanceof LevelChunk chunk)) {
                continue;
            }

            LevelChunkSection[] sections = chunk.getSections();

            for (int i = 0; i < sections.length; i++) {

                int baseY = SectionPos.sectionToBlockCoord(
                        client.level.getMinSectionY() + i);

                if (baseY + 15 < minY || baseY > maxY) {
                    continue;
                }

                LevelChunkSection section = sections[i];

                if (section.hasOnlyAir() || !section.maybeHas(interesting)) {
                    continue;
                }

                snapshots.add(new Snapshot(
                        SectionPos.sectionToBlockCoord(chunkPos.x()),
                        baseY,
                        SectionPos.sectionToBlockCoord(chunkPos.z()),
                        section.getStates().copy()
                ));
                copies++;
            }
        }

        if (chunkQueue.isEmpty()) {
            List<Snapshot> work = snapshots;
            Request job = request;
            snapshots = new ArrayList<>();
            pending = CompletableFuture.supplyAsync(() -> scan(job, work), WORKER);
        }
    }

    // Background thread: only touches the copies, never the live world.
    private static ScanResult scan(Request job, List<Snapshot> work) {

        BlockPos center = job.center();
        int r = job.radius();

        List<BlockPos> found = new ArrayList<>();
        List<BlockPos> obsidian = new ArrayList<>();

        for (Snapshot snapshot : work) {
            for (int y = 0; y < 16; y++) {

                int worldY = snapshot.minY() + y;
                if (Math.abs(worldY - center.getY()) > r) continue;

                for (int z = 0; z < 16; z++) {

                    int worldZ = snapshot.minZ() + z;
                    if (Math.abs(worldZ - center.getZ()) > r) continue;

                    for (int x = 0; x < 16; x++) {

                        int worldX = snapshot.minX() + x;
                        if (Math.abs(worldX - center.getX()) > r) continue;

                        BlockState state = snapshot.states().get(x, y, z);

                        if (state.is(Blocks.OBSIDIAN)) {
                            obsidian.add(new BlockPos(worldX, worldY, worldZ));
                        } else if (!job.nodeMode() && matches(state)) {
                            found.add(new BlockPos(worldX, worldY, worldZ));
                        }
                    }
                }
            }
        }

        return new ScanResult(nearest(found, center), obsidian);
    }

    private static List<BlockPos> nearest(List<BlockPos> positions, BlockPos center) {

        positions.sort(Comparator.comparingDouble(pos -> pos.distSqr(center)));

        return List.copyOf(
                positions.subList(0, Math.min(MAX_TARGETS, positions.size())));
    }

    private void finishScan(Minecraft client) {

        Request job = request;
        CompletableFuture<ScanResult> done = pending;

        request = null;
        pending = null;
        delay = Math.max(timer.value, MIN_SCAN_DELAY);

        if (done.isCompletedExceptionally()) {
            result = "Ender Finder: scan failed";
            return;
        }

        // Settings changed while scanning: discard and rescan now.
        if (job.nodeMode() != obsidianNode.on()) {
            delay = 0;
            return;
        }

        ScanResult scanned = done.join();
        knownObsidian.addAll(scanned.obsidian());

        if (job.nodeMode()) {
            publishNodes(client);
        } else {
            publish(scanned.matches(), "Ender Node",
                    client.player.blockPosition());
        }
    }

    private void publishNodes(Minecraft client) {

        BlockPos center = client.player.blockPosition();
        int r = radius.value;
        List<BlockPos> nodes = new ArrayList<>();

        for (BlockPos pos : confirmedNodes) {

            if (Math.abs(pos.getX() - center.getX()) <= r
                    && Math.abs(pos.getY() - center.getY()) <= r
                    && Math.abs(pos.getZ() - center.getZ()) <= r
                    && client.level.hasChunkAt(pos)
                    && matches(client.level.getBlockState(pos))) {

                nodes.add(pos);
            }
        }

        publish(nearest(nodes, center), "Obsidian Node", center);
    }

    private void publish(List<BlockPos> found, String name, BlockPos center) {

        targets = found;

        if (found.isEmpty()) {
            result = name + ": none within " + radius.value;
            return;
        }

        BlockPos best = found.get(0);

        result = name + ": "
                + best.getX() + " "
                + best.getY() + " "
                + best.getZ()
                + " (" + Math.round(Math.sqrt(best.distSqr(center))) + "m)";
    }

    private void updateObsidianConversions(Minecraft client) {

        var iterator = knownObsidian.iterator();

        while (iterator.hasNext()) {

            BlockPos pos = iterator.next();

            if (!client.level.hasChunkAt(pos)) {
                continue;
            }

            BlockState state = client.level.getBlockState(pos);

            // Obsidian became purple stained terracotta.
            if (matches(state)) {

                confirmedNodes.add(pos);
                iterator.remove();

            } else if (!state.is(Blocks.OBSIDIAN)) {

                // Changed into something else: not an Ender Node.
                iterator.remove();
            }
        }
    }

    // An Ender Node is purple stained terracotta.
    private static boolean matches(BlockState state) {
        return state.is(Blocks.DYED_TERRACOTTA.purple());
    }

    private void renderWorld() {

        Minecraft client = Minecraft.getInstance();
        List<BlockPos> current = targets;

        if (!isEnabled()
                || client.level == null
                || client.player == null
                || current.isEmpty()) {
            return;
        }

        boolean drawBoxes = esp.on();
        boolean drawLines = tracers.on();

        if (!drawBoxes && !drawLines) {
            return;
        }

        GizmoStyle style = GizmoStyle.stroke(COLOR, 2.0F);

        var camera = client.gameRenderer.mainCamera();
        var forward = camera.forwardVector();

        // One block straight ahead of the camera projects onto the crosshair.
        Vec3 start = camera.position().add(
                forward.x(),
                forward.y(),
                forward.z()
        );

        for (BlockPos pos : current) {

            if (drawBoxes) {
                Gizmos.cuboid(pos, style)
                        .setAlwaysOnTop();
            }

            if (drawLines) {
                Gizmos.line(start, Vec3.atCenterOf(pos), COLOR, 1.5F)
                        .setAlwaysOnTop();
            }
        }
    }

    // Drops all state. A running job finishes but its result is ignored.
    private void reset() {

        delay = 0;
        monitorDelay = 0;
        targets = List.of();

        chunkQueue.clear();
        snapshots = new ArrayList<>();
        request = null;
        pending = null;

        knownObsidian.clear();
        confirmedNodes.clear();
    }

    @Override
    public void onDisable(Minecraft client) {

        reset();
        result = "Ender Finder: searching...";
    }

    @Override
    public void render(
            GuiGraphicsExtractor graphics,
            Minecraft client
    ) {

        graphics.text(
                client.font,
                result,
                4,
                44,
                0xFF55FFFF,
                true
        );
    }
}