package mbadvisor;

import java.util.*;

/** Stats and rules of thumb. Plain Java, no game code. */
public final class Advice {
    public int prestige = 1, weightLimit = 100;
    public String rank = "H", mine = "H";
    public double shards = 8050, gems = 44400;
    public Set<String> equipped = new TreeSet<>();
    public Map<String, Long> boosts = new LinkedHashMap<>();
    public boolean hidden = false;

    // weights from the MineBounds wiki
    static final Map<String, Integer> WEIGHT = new LinkedHashMap<>();
    static {
        String all = "fortune 20,speculator 15,x mine 30,magnetic 10,collector 15,refine 10,affinity 15,alchemy 25,analyzer 20,"
            + "arc 25,archaeologist 30,black hole 25,blast 25,bore 25,byte 25,cascade 25,cavern maker 30,chain bomb 20,"
            + "combo breaker 20,depth charge 30,dig site 15,double up 20,expansion 25,geode 25,high roller 15,hot streak 30,"
            + "link 20,lucky break 30,materialist 10,melter 25,metamorphosis 20,minecart 20,mineralize 15,mother lode 25,"
            + "mystic projection 20,numeration 25,opulence 20,overclock 30,pressure point 25,prospector 20,pulse 30,"
            + "rabbit's foot 20,recycle 20";
        for (String e : all.split(",")) {
            int i = e.lastIndexOf(' ');
            WEIGHT.put(e.substring(0, i), Integer.parseInt(e.substring(i + 1)));
        }
    }
    private static final String[] STARTERS = {"fortune", "speculator", "x mine", "magnetic", "collector", "refine"};
    private static final int[] COST = {700, 700, 1000, 400, 400, 400};
    private static final int[] UNLOCK = {0, 0, 0, 0, 2, 4};

    static double parse(String s) {
        s = s.trim().toUpperCase(Locale.ROOT).replace(",", "");
        double m = s.endsWith("K") ? 1e3 : s.endsWith("M") ? 1e6 : 1;
        if (m > 1) s = s.substring(0, s.length() - 1);
        double v = Double.parseDouble(s) * m;
        if (!(v >= 0) || Double.isInfinite(v)) throw new NumberFormatException(s);
        return v;
    }

    public int weight() {
        return equipped.stream().mapToInt(e -> WEIGHT.getOrDefault(e, 0)).sum();
    }

    public List<String> lines(long now) {
        List<String> out = new ArrayList<>();
        int used = weight();
        out.add("P" + prestige + " " + rank + "  weight " + used + "/" + weightLimit);
        if (used > weightLimit) out.add("! Overweight: ALL enchants are off");
        if (equipped.size() > 8) out.add("! More than 8 enchants entered");
        if (mine.compareTo(rank) < 0) out.add("! Move up to mine " + rank + " (losing XP)");
        for (int i = 0; i < STARTERS.length; i++) {
            if (equipped.contains(STARTERS[i]) || (prestige == 0 && rank.charAt(0) - 'A' < UNLOCK[i])) continue;
            String n = STARTERS[i];
            if (used + WEIGHT.get(n) > weightLimit || equipped.size() >= 8) out.add("Next enchant " + n + " won't fit yet");
            else if (shards >= COST[i]) out.add("Get " + n + " (" + COST[i] + " shards) or equip it");
            else out.add("Save " + (long) (COST[i] - shards) + " shards for " + n);
            break;
        }
        if (equipped.containsAll(List.of(STARTERS))) out.add("Level your enchants evenly");
        if (prestige >= 2 && weightLimit < 110) {
            out.add(gems >= 50000 ? "You can buy the Deepslate pickaxe" : "Save " + (long) (50000 - gems) + " gems for Deepslate");
        }
        boolean any = false;
        for (var b : boosts.entrySet()) {
            long left = (b.getValue() - now) / 1000;
            if (left <= 0) continue;
            any = true;
            out.add(b.getKey() + " " + left / 60 + "m " + left % 60 + "s");
        }
        if (!any) out.add("No boosts: stack them before a long session");
        return out;
    }
}
