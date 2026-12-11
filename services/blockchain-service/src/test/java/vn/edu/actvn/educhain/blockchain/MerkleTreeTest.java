package vn.edu.actvn.educhain.blockchain;

import org.junit.jupiter.api.Test;
import vn.edu.actvn.educhain.shared.util.Hashing;

import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MerkleTreeTest {
    private static List<String> leaves(int n) {
        List<String> l = new ArrayList<>();
        for (int i = 0; i < n; i++) l.add(Hashing.sha256Hex("van-bang-" + i));
        return l;
    }

    @Test
    void singleLeafRootIsLeaf() {
        List<String> l = leaves(1);
        assertEquals(l.get(0), new MerkleTree(l).root());
    }

    @Test
    void twoLeavesRootIsHashOfConcatenation() {
        List<String> l = leaves(2);
        byte[] expected = MerkleTree.sha256(HexFormat.of().parseHex(l.get(0)), HexFormat.of().parseHex(l.get(1)));
        assertEquals(HexFormat.of().formatHex(expected), new MerkleTree(l).root());
    }

    @Test
    void everyProofVerifiesForOddAndEvenSizes() {
        for (int n : new int[]{1, 2, 3, 5, 8, 13, 200, 201}) {
            List<String> l = leaves(n);
            MerkleTree t = new MerkleTree(l);
            for (int i = 0; i < n; i++) {
                assertTrue(MerkleTree.verify(l.get(i), t.proof(i), t.root()), "n=" + n + " i=" + i);
            }
        }
    }

    @Test
    void tamperedLeafFailsVerification() {
        List<String> l = leaves(7);
        MerkleTree t = new MerkleTree(l);
        assertFalse(MerkleTree.verify(Hashing.sha256Hex("gia-mao"), t.proof(3), t.root()));
    }
}
