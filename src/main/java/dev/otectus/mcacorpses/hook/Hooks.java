package dev.otectus.mcacorpses.hook;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Tracks optional Mixin hooks and whether their target call sites landed at runtime.
 */
public final class Hooks {

    public static final String CORPSE_RENDERER = "corpse.renderer";
    public static final String MCA_HEADSTONES = "mca.headstones";
    public static final String RECRUITS_CORPSE_SPAWNER = "recruits.corpse_spawner";

    public record Contract(String id, String owner, String target, String descriptor,
                           String side, String failure) {
    }

    public static final List<Contract> CONTRACTS = List.of(
            new Contract(CORPSE_RENDERER, "corpse",
                    "CorpseRenderer",
                    "render(<CorpseEntity>, F, F, PoseStack, MultiBufferSource, I)V",
                    "client",
                    "MCA villager corpses fall back to Corpse's default player renderer"),
            new Contract(MCA_HEADSTONES, "mca",
                    "Relationship",
                    "onDeath(DamageSource)V and placeTombstone(ServerLevel, BlockPos)Optional",
                    "server",
                    "MCA Reborn may still place or fill headstones after villager deaths"),
            new Contract(RECRUITS_CORPSE_SPAWNER, "recruits",
                    "RecruitCorpseSpawner",
                    "spawnCorpse(<AbstractInventoryEntity>)Z",
                    "server",
                    "bridged Villager Recruits would also spawn Recruits' own corpse alongside MCA: Corpses"));

    static final Map<String, String> HANDLERS = Map.of(
            "mcacorpses$renderMcaCorpse", CORPSE_RENDERER,
            "mcacorpses$skipEmptyHeadstone", MCA_HEADSTONES,
            "mcacorpses$skipHeadstonePlacement", MCA_HEADSTONES,
            "mcacorpses$suppressRecruitCorpse", RECRUITS_CORPSE_SPAWNER);

    private static final Map<String, Integer> INJECTED = new ConcurrentHashMap<>();
    private static final Map<String, String> TARGETS = new ConcurrentHashMap<>();
    private static final Map<String, AtomicLong> CALLS = new ConcurrentHashMap<>();

    private Hooks() {
    }

    static void recordInjections(String handler, String targetClass, int count) {
        String hook = HANDLERS.get(handler);
        if (hook == null || count <= 0) {
            return;
        }
        INJECTED.merge(handler, count, Integer::sum);
        TARGETS.put(hook, targetClass);
    }

    public static boolean armed(String hook) {
        boolean any = false;
        for (Map.Entry<String, String> handler : HANDLERS.entrySet()) {
            if (handler.getValue().equals(hook)) {
                any = true;
                if (INJECTED.getOrDefault(handler.getKey(), 0) < 1) {
                    return false;
                }
            }
        }
        return any;
    }

    public static void called(String hook) {
        CALLS.computeIfAbsent(hook, key -> new AtomicLong()).incrementAndGet();
    }

    public static long calls(String hook) {
        AtomicLong count = CALLS.get(hook);
        return count == null ? 0L : count.get();
    }

    public static String target(String hook) {
        return TARGETS.get(hook);
    }

    public static List<String> describe() {
        Map<String, Integer> perHook = new LinkedHashMap<>();
        for (Map.Entry<String, String> handler : HANDLERS.entrySet()) {
            perHook.merge(handler.getValue(), INJECTED.getOrDefault(handler.getKey(), 0), Integer::sum);
        }
        List<String> lines = new ArrayList<>();
        for (Contract contract : CONTRACTS) {
            lines.add(contract.id() + ": " + (armed(contract.id()) ? "armed" : "not armed")
                    + " (" + perHook.getOrDefault(contract.id(), 0) + " call site(s)"
                    + (TARGETS.containsKey(contract.id()) ? " in " + TARGETS.get(contract.id()) : "")
                    + ", run " + calls(contract.id()) + " time(s))");
        }
        return lines;
    }

    static void resetForTest() {
        INJECTED.clear();
        TARGETS.clear();
        CALLS.clear();
    }
}
