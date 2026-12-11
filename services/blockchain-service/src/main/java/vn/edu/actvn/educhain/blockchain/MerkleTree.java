package vn.edu.actvn.educhain.blockchain;

import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

/**
 * Cay Merkle SHA-256 tren cac gia tri bam van bang (muc 5.3.2, [17]).
 * Nut cha = SHA-256(trai || phai); tang co so le thi nhan doi nut cuoi.
 */
public final class MerkleTree {
    public record Step(String sibling, boolean siblingOnLeft) {}

    private final List<List<byte[]>> levels = new ArrayList<>();

    public MerkleTree(List<String> leafHashesHex) {
        if (leafHashesHex.isEmpty()) throw new IllegalArgumentException("Cay Merkle can it nhat mot la");
        List<byte[]> level = leafHashesHex.stream().map(h -> HexFormat.of().parseHex(h)).toList();
        levels.add(level);
        while (level.size() > 1) {
            List<byte[]> next = new ArrayList<>();
            for (int i = 0; i < level.size(); i += 2) {
                byte[] l = level.get(i);
                byte[] r = i + 1 < level.size() ? level.get(i + 1) : l;
                next.add(sha256(l, r));
            }
            levels.add(next);
            level = next;
        }
    }

    public String root() {
        return HexFormat.of().formatHex(levels.get(levels.size() - 1).get(0));
    }

    public List<Step> proof(int leafIndex) {
        List<Step> path = new ArrayList<>();
        int idx = leafIndex;
        for (int d = 0; d < levels.size() - 1; d++) {
            List<byte[]> level = levels.get(d);
            boolean right = idx % 2 == 1;
            int sib = right ? idx - 1 : Math.min(idx + 1, level.size() - 1);
            path.add(new Step(HexFormat.of().formatHex(level.get(sib)), right));
            idx /= 2;
        }
        return path;
    }

    public static boolean verify(String leafHex, List<Step> proof, String rootHex) {
        byte[] cur = HexFormat.of().parseHex(leafHex);
        for (Step s : proof) {
            byte[] sib = HexFormat.of().parseHex(s.sibling());
            cur = s.siblingOnLeft() ? sha256(sib, cur) : sha256(cur, sib);
        }
        return HexFormat.of().formatHex(cur).equalsIgnoreCase(rootHex);
    }

    static byte[] sha256(byte[] a, byte[] b) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(a);
            md.update(b);
            return md.digest();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
