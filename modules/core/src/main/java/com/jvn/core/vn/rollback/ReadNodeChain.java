package com.jvn.core.vn.rollback;

import java.util.HashSet;
import java.util.Set;

/**
 * An unchangeable record of the story nodes that have been read, linked from newest to oldest.
 *
 * <p>Adding a node makes a new link and leaves the older ones as they were, so rollback entries can
 * each remember what had been read by sharing one chain instead of copying the whole set.</p>
 */
public final class ReadNodeChain {
    /** The chain without any nodes. It ends every other chain and must be compared with {@code ==}. */
    public static final ReadNodeChain EMPTY = new ReadNodeChain(null, null);

    private final ReadNodeChain older;
    private final Integer nodeIndex;

    /** Creates a link. Only {@link #EMPTY} has no older link and no node. */
    private ReadNodeChain(ReadNodeChain older, Integer nodeIndex) {
        this.older = older;
        this.nodeIndex = nodeIndex;
    }

    /** Returns a chain with all these nodes. */
    public static ReadNodeChain of(Set<Integer> nodeIndexes) {
        ReadNodeChain chain = EMPTY;
        for (Integer nodeIndex : nodeIndexes) chain = chain.plus(nodeIndex);
        return chain;
    }

    /** Returns this chain with one more node. The caller makes sure the node isn't in it already. */
    public ReadNodeChain plus(Integer nodeIndex) {
        return new ReadNodeChain(this, nodeIndex);
    }

    /** Copies the nodes into a new set, which takes time in proportion to their number. */
    public Set<Integer> toSet() {
        Set<Integer> nodeIndexes = new HashSet<>();
        for (ReadNodeChain link = this; link != EMPTY; link = link.older) nodeIndexes.add(link.nodeIndex);
        return nodeIndexes;
    }
}
