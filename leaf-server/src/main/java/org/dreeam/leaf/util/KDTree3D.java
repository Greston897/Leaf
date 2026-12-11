package org.dreeam.leaf.util;

public final class KDTree3D {

    private static final double[] EMPTY_DOUBLES = {};
    private static final int[] EMPTY_INTS = {};
    private static final boolean[] EMPTY_BOOLEANS = {};
    private static final boolean ENABLE_FMA = LeafConstants.ENABLE_FMA;

    private static final int INITIAL_CAPACITY = 8;

    /// indicate empty on [#search]
    /// indicate leaf node on [#nrl]
    private static final int SENTINEL = -1;
    // Reused primitive build stack: no per-node objects on each rebuild.
    private int[] stackParent = EMPTY_INTS;
    private int[] stackOffset = EMPTY_INTS;
    private int[] stackLength = EMPTY_INTS;
    private int[] stackDepth = EMPTY_INTS;
    private boolean[] stackLeft = EMPTY_BOOLEANS;
    private int[] search = EMPTY_INTS;
    /// [#SENTINEL] for leaf / right node index for internal
    private int[] nrl = EMPTY_INTS;
    // x coordinate for leaf / split for internal
    private double[] nxl = EMPTY_DOUBLES;
    // y coordinate for leaf
    private double[] nyl = EMPTY_DOUBLES;
    // z coordinate for leaf
    private double[] nzl = EMPTY_DOUBLES;
    // index for leaf
    private int[] nil = EMPTY_INTS;

    public void build(final double[][] coords, final int[] indices) {
        if (indices.length == 0 || coords.length != 3) {
            ensureSearch(0, 0);
            return;
        }
        for (int i = 0; i < indices.length; i++) {
            indices[i] = i;
        }

        int st = 0;
        ensureConstruct(st);
        pushNode(st++, SENTINEL, false, 0, indices.length, 0);
        int nodeLen = 0;
        while (st != 0) {
            ensureNode(nodeLen);
            --st;
            // Pop every field before pushing: the children reuse this stack slot.
            final int parent = stackParent[st];
            final boolean left = stackLeft[st];
            final int offset = stackOffset[st];
            final int len = stackLength[st];
            final int depth = stackDepth[st];
            final int curr = nodeLen++;
            if (len <= 1) {
                final int p = indices[offset];
                nrl[curr] = SENTINEL;
                nxl[curr] = coords[0][p];
                nyl[curr] = coords[1][p];
                nzl[curr] = coords[2][p];
                nil[curr] = p;
            } else {
                final int axis = depth % 3;
                final int med = (len - 1) / 2;
                final int k = offset + med;
                final double[] coord = coords[axis];
                PartialSort.nthElement(indices, coord, offset, offset + len - 1, k);

                nxl[curr] = coord[indices[k]];

                ensureConstruct(st);
                pushNode(st++, curr, false, offset + med + 1, len - med - 1, depth + 1);
                pushNode(st++, curr, true, offset, med + 1, depth + 1);
            }
            if (parent != SENTINEL) {
                nrl[parent] = left ? SENTINEL : curr;
            }
        }

        ensureSearch(indices.length, nodeLen);
    }

    private void ensureSearch(final int length, final int nodeLen) {
        if (search.length < nodeLen + 8) {
            search = new int[nodeLen + 8];
        }
        search[0] = length == 0 ? SENTINEL : 0;
    }

    private void ensureConstruct(final int st) {
        if (st + 1 < stackParent.length) {
            return;
        }
        final int newLen = stackParent.length + 2;
        final int capacity = Math.max(INITIAL_CAPACITY, newLen + (newLen >> 1));
        stackParent = java.util.Arrays.copyOf(stackParent, capacity);
        stackOffset = java.util.Arrays.copyOf(stackOffset, capacity);
        stackLength = java.util.Arrays.copyOf(stackLength, capacity);
        stackDepth = java.util.Arrays.copyOf(stackDepth, capacity);
        stackLeft = java.util.Arrays.copyOf(stackLeft, capacity);
    }

    private void pushNode(final int index, final int parent, final boolean left, final int offset, final int len, final int depth) {
        stackParent[index] = parent;
        stackLeft[index] = left;
        stackOffset[index] = offset;
        stackLength[index] = len;
        stackDepth[index] = depth;
    }

    private void ensureNode(final int preserve) {
        int length = preserve + 1;
        if (length < nrl.length) {
            return;
        }
        length += length >> 1;
        if (length < INITIAL_CAPACITY) {
            length = INITIAL_CAPACITY;
        }
        nrl = it.unimi.dsi.fastutil.ints.IntArrays.forceCapacity(nrl, length, preserve);
        nxl = it.unimi.dsi.fastutil.doubles.DoubleArrays.forceCapacity(nxl, length, preserve);
        nyl = it.unimi.dsi.fastutil.doubles.DoubleArrays.forceCapacity(nyl, length, preserve);
        nzl = it.unimi.dsi.fastutil.doubles.DoubleArrays.forceCapacity(nzl, length, preserve);
        nil = it.unimi.dsi.fastutil.ints.IntArrays.forceCapacity(nil, length, preserve);
    }

    private static double euclideanDistanceSquared(double dx, double dy, double dz) {
        return ENABLE_FMA
            ? Math.fma(dz, dz, Math.fma(dy, dy, dx * dx))
            : dx * dx + dy * dy + dz * dz;
    }

    public boolean isEmpty() {
        return this.search.length == 0 || this.search[0] == SENTINEL;
    }

    public double nearestSqr(final double tx, final double ty, final double tz, double dist) {
        final int[] stack = this.search;
        final int[] nrl = this.nrl;
        final double[] nxl = this.nxl;
        final double[] nyl = this.nyl;
        final double[] nzl = this.nzl;
        if (stack.length == 0 || stack[0] == SENTINEL) {
            return Double.POSITIVE_INFINITY;
        }
        int i = 0, j = 0, curr = 0, right;
        while (true) {
            right = nrl[j];
            if (right == SENTINEL) {
                final double dx = nxl[j] - tx;
                final double dy = nyl[j] - ty;
                final double dz = nzl[j] - tz;
                dist = Math.min(dist, euclideanDistanceSquared(dx, dy, dz));
                break;
            } else {
                final int axis = curr == 2 ? 0 : curr + 1;
                final int mark = axis << 30;
                final int left = j + 1;
                final double delta = (curr == 0 ? tx : curr == 1 ? ty : tz) - nxl[j];
                final boolean push = delta * delta < dist;
                if (delta < 0.0) {
                    if (push) {
                        stack[i++] = right | mark;
                    }
                    j = left;
                } else {
                    if (push) {
                        stack[i++] = left | mark;
                    }
                    j = right;
                }
                curr = axis;
            }
        }
        while (i != 0) {
            j = stack[--i];
            final int k = j & 0x3FFF_FFFF;
            right = nrl[k];
            if (right == SENTINEL) {
                final double dx = nxl[k] - tx;
                final double dy = nyl[k] - ty;
                final double dz = nzl[k] - tz;
                dist = Math.min(dist, euclideanDistanceSquared(dx, dy, dz));
            } else {
                final int axis = j >>> 30;
                final int mark = (axis == 2 ? 0 : axis + 1) << 30;
                final int left = (k + 1) | mark;
                final double delta = (axis == 0 ? tx : axis == 1 ? ty : tz) - nxl[k];
                final boolean push = delta * delta < dist;
                if (delta < 0.0) {
                    // near = left, far = right, left first
                    if (push) {
                        stack[i++] = right | mark;
                    }
                    stack[i++] = left;
                } else {
                    // near = right, far = left, right first
                    if (push) {
                        stack[i++] = left;
                    }
                    stack[i++] = right | mark;
                }
            }
        }
        return dist;
    }

    public int nearestIdx(final double tx, final double ty, final double tz, double dist) {
        final int[] stack = this.search;
        final int[] nrl = this.nrl;
        final double[] nxl = this.nxl;
        final double[] nyl = this.nyl;
        final double[] nzl = this.nzl;
        if (stack.length == 0 || stack[0] == SENTINEL) {
            return -1;
        }
        int i = 0, j = 0, curr = 0, nearest = -1, right;
        while (true) {
            right = nrl[j];
            if (right == SENTINEL) {
                final double dx = nxl[j] - tx;
                final double dy = nyl[j] - ty;
                final double dz = nzl[j] - tz;
                final double candidate = euclideanDistanceSquared(dx, dy, dz);
                if (candidate < dist) {
                    dist = candidate;
                    nearest = nil[j];
                }
                break;
            } else {
                final int axis = curr == 2 ? 0 : curr + 1;
                final int mark = axis << 30;
                final int left = j + 1;
                final double delta = (curr == 0 ? tx : curr == 1 ? ty : tz) - nxl[j];
                final boolean push = delta * delta < dist;
                if (delta < 0.0) {
                    if (push) {
                        stack[i++] = right | mark;
                    }
                    j = left;
                } else {
                    if (push) {
                        stack[i++] = left | mark;
                    }
                    j = right;
                }
                curr = axis;
            }
        }
        while (i != 0) {
            j = stack[--i];
            final int k = j & 0x3FFF_FFFF;
            right = nrl[k];
            if (right == SENTINEL) {
                final double dx = nxl[k] - tx;
                final double dy = nyl[k] - ty;
                final double dz = nzl[k] - tz;
                final double candidate = euclideanDistanceSquared(dx, dy, dz);
                if (candidate < dist) {
                    dist = candidate;
                    nearest = nil[k];
                }
            } else {
                final int axis = j >>> 30;
                final int mark = (axis == 2 ? 0 : axis + 1) << 30;
                final int left = (k + 1) | mark;
                final double delta = (axis == 0 ? tx : axis == 1 ? ty : tz) - nxl[k];
                final boolean push = delta * delta < dist;
                if (delta < 0.0) {
                    // near = left, far = right, left first
                    if (push) {
                        stack[i++] = right | mark;
                    }
                    stack[i++] = left;
                } else {
                    // near = right, far = left, right first
                    if (push) {
                        stack[i++] = left;
                    }
                    stack[i++] = right | mark;
                }
            }
        }
        return nearest;
    }

}
