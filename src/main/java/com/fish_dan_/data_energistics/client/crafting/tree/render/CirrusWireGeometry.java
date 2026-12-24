package com.fish_dan_.data_energistics.client.crafting.tree.render;

import com.fish_dan_.data_energistics.common.crafting.tree.layout.CraftingPlanGraphLayout.Point;

import it.unimi.dsi.fastutil.longs.Long2FloatMap;
import it.unimi.dsi.fastutil.longs.Long2FloatMaps;
import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;

/*
 * Extracted from CalculatorCirrus (MIT), vfyjxf, c9ae9cf0b20008432c1a0c1fd93fd9f088287f96.
 * Original DagHitTester.computeNetVertexCaps/chamferPolyline and FactoryEdgeRenderer.simplifyOrthogonal.
 * Only the local Point type replaces CloudLib FloatPos; no tuning constants or geometry algorithm changed.
 *
 * MIT License
 *
 * Copyright (c) 2024 vfyjxf
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
public final class CirrusWireGeometry {

    private CirrusWireGeometry() {}

    /**
     * Minimum straight terminal stem kept clear of the last 45-degree chamfer so arrowheads never sit on a diagonal
     * bend.
     */
    public static final float terminalArrowClearancePx = 11.5f;

    /** Quantized 0.5px spatial key for matching shared orthogonal vertices across sibling edges. */
    public static long vertexKey(float x, float y) {
        return (((long) Math.round(x * 2.0f)) << 32) ^ (Math.round(y * 2.0f) & 0xFFFFFFFFL);
    }

    /**
     * Analyzes all raw orthogonal polylines of one electrical net to:
     * <ol>
     * <li>Pin every degree &gt;= 3 orthogonal T-junction or 4-way cross to {@code cap = 0} so
     * 45-degree chamfers never peel off a shared trunk or collinear pass-through;</li>
     * <li>Keep adjacent bends clear of nearby T-junction teardrops by {@code teeClearancePx};</li>
     * <li>Synchronize shared outer L-corner chamfer radii across sibling branches via {@code min}.</li>
     * </ol>
     */
    public static Long2FloatMap computeNetVertexCaps(
                                                     ObjectList<float[]> rawPolylines,
                                                     float @Nullable [] terminalClearances,
                                                     float defaultTerminalClearance,
                                                     float teeClearancePx) {
        if (rawPolylines == null || rawPolylines.size() < 2) {
            return Long2FloatMaps.EMPTY_MAP;
        }
        ObjectList<float[]> hSegs = new ObjectArrayList<>();
        ObjectList<float[]> vSegs = new ObjectArrayList<>();
        for (int p = 0; p < rawPolylines.size(); p++) {
            float[] pts = rawPolylines.get(p);
            int count = pts.length / 2;
            for (int i = 0; i < count - 1; i++) {
                float ax = pts[i * 2];
                float ay = pts[i * 2 + 1];
                float bx = pts[(i + 1) * 2];
                float by = pts[(i + 1) * 2 + 1];
                if (Math.abs(ay - by) < 0.25f && Math.abs(bx - ax) > 0.25f) {
                    hSegs.add(new float[] { (ay + by) * 0.5f, Math.min(ax, bx), Math.max(ax, bx) });
                } else if (Math.abs(ax - bx) < 0.25f && Math.abs(by - ay) > 0.25f) {
                    vSegs.add(new float[] { (ax + bx) * 0.5f, Math.min(ay, by), Math.max(ay, by) });
                }
            }
        }
        Long2FloatMap caps = new Long2FloatOpenHashMap();
        ObjectList<float[]> pinnedTees = new ObjectArrayList<>();
        var checkedCandidates = new LongOpenHashSet();
        for (int hi = 0; hi < hSegs.size(); hi++) {
            float[] h = hSegs.get(hi);
            for (int vi = 0; vi < vSegs.size(); vi++) {
                float[] v = vSegs.get(vi);
                float vx = v[0];
                float hy = h[0];
                if (vx < h[1] - 0.45f || vx > h[2] + 0.45f || hy < v[1] - 0.45f || hy > v[2] + 0.45f) {
                    continue;
                }
                long key = vertexKey(vx, hy);
                if (!checkedCandidates.add(key)) {
                    continue;
                }
                if (countOrthogonalArms(vx, hy, hSegs, vSegs) >= 3) {
                    caps.put(key, 0.0f);
                    pinnedTees.add(new float[] { vx, hy });
                }
            }
        }
        for (int p = 0; p < rawPolylines.size(); p++) {
            float[] pts = rawPolylines.get(p);
            int count = pts.length / 2;
            if (count < 3) {
                continue;
            }
            float termClear = (terminalClearances != null && p < terminalClearances.length) ? terminalClearances[p] : defaultTerminalClearance;
            for (int idx = 1; idx < count - 1; idx++) {
                float px = pts[(idx - 1) * 2];
                float py = pts[(idx - 1) * 2 + 1];
                float cx = pts[idx * 2];
                float cy = pts[idx * 2 + 1];
                float nx = pts[(idx + 1) * 2];
                float ny = pts[(idx + 1) * 2 + 1];
                float len0 = (float) Math.hypot(cx - px, cy - py);
                float len1 = (float) Math.hypot(nx - cx, ny - cy);
                float localLimit = Math.min(len0, len1) * 0.38f;
                if (idx == count - 2 && termClear > 0.0f) {
                    localLimit = Math.min(localLimit, Math.max(0.0f, len1 - termClear));
                }
                for (int ti = 0; ti < pinnedTees.size(); ti++) {
                    float[] tee = pinnedTees.get(ti);
                    boolean aligned = Math.abs(cx - tee[0]) < 0.5f || Math.abs(cy - tee[1]) < 0.5f;
                    if (aligned) {
                        float dist = (float) Math.hypot(cx - tee[0], cy - tee[1]);
                        if (dist < 0.5f) {
                            localLimit = 0.0f;
                        } else if (dist < 20.0f) {
                            localLimit = Math.min(localLimit, Math.max(0.0f, dist - teeClearancePx));
                        }
                    }
                }
                caps.mergeFloat(vertexKey(cx, cy), localLimit, Math::min);
            }
        }
        return caps;
    }

    private static int countOrthogonalArms(float x, float y, ObjectList<float[]> hSegs, ObjectList<float[]> vSegs) {
        boolean posX = false;
        boolean negX = false;
        for (int i = 0; i < hSegs.size(); i++) {
            float[] h = hSegs.get(i);
            if (Math.abs(h[0] - y) <= 0.45f) {
                if (h[1] <= x + 0.45f && h[2] > x + 0.45f) {
                    posX = true;
                }
                if (h[2] >= x - 0.45f && h[1] < x - 0.45f) {
                    negX = true;
                }
                if (posX && negX) {
                    break;
                }
            }
        }
        boolean posY = false;
        boolean negY = false;
        for (int i = 0; i < vSegs.size(); i++) {
            float[] v = vSegs.get(i);
            if (Math.abs(v[0] - x) <= 0.45f) {
                if (v[1] <= y + 0.45f && v[2] > y + 0.45f) {
                    posY = true;
                }
                if (v[2] >= y - 0.45f && v[1] < y - 0.45f) {
                    negY = true;
                }
                if (posY && negY) {
                    break;
                }
            }
        }
        return (posX ? 1 : 0) + (negX ? 1 : 0) + (posY ? 1 : 0) + (negY ? 1 : 0);
    }

    public static float[] chamferPolyline(float[] pts, float maxChamfer) {
        return chamferPolyline(pts, maxChamfer, terminalArrowClearancePx);
    }

    public static float[] chamferPolyline(float[] pts, float maxChamfer, float terminalClearance) {
        return chamferPolylineWithVertexCaps(pts, maxChamfer, Long2FloatMaps.EMPTY_MAP, terminalClearance);
    }

    /**
     * Applies 45-degree PCB chamfers to free outer L-bends while respecting per-vertex chamfer caps
     * so shared trunk T/cross junctions remain exact 90-degree anchors and sibling branches sharing
     * an outer corner always follow the identical chamfer radius without splitting apart.
     */
    public static float[] chamferPolylineWithVertexCaps(
                                                        float[] pts,
                                                        float maxChamfer,
                                                        Long2FloatMap vertexCaps,
                                                        float terminalClearance) {
        int count = pts.length / 2;
        if (count < 3 || maxChamfer <= 0.5f) {
            return pts;
        }
        boolean hasCaps = vertexCaps != null && !vertexCaps.isEmpty();
        float[] buf = new float[count * 4 - 4];
        int w = 0;
        buf[w++] = pts[0];
        buf[w++] = pts[1];
        for (int index = 1; index < count - 1; index++) {
            float px = pts[(index - 1) * 2];
            float py = pts[(index - 1) * 2 + 1];
            float cx = pts[index * 2];
            float cy = pts[index * 2 + 1];
            float nx = pts[(index + 1) * 2];
            float ny = pts[(index + 1) * 2 + 1];
            float cap = hasCaps ? vertexCaps.getOrDefault(vertexKey(cx, cy), Float.POSITIVE_INFINITY) : Float.POSITIVE_INFINITY;
            if (cap < 1.2f) {
                buf[w++] = cx;
                buf[w++] = cy;
                continue;
            }
            float dx0 = cx - px;
            float dy0 = cy - py;
            float dx1 = nx - cx;
            float dy1 = ny - cy;
            float len0 = (float) Math.hypot(dx0, dy0);
            float len1 = (float) Math.hypot(dx1, dy1);
            if (len0 < 1e-4f || len1 < 1e-4f) {
                buf[w++] = cx;
                buf[w++] = cy;
                continue;
            }
            float chamfer = Math.min(maxChamfer, Math.min(len0, len1) * 0.38f);
            if (index == count - 2 && terminalClearance > 0.0f) {
                chamfer = Math.min(chamfer, Math.max(0.0f, len1 - terminalClearance));
            }
            chamfer = Math.min(chamfer, cap);
            if (chamfer < 1.2f) {
                buf[w++] = cx;
                buf[w++] = cy;
                continue;
            }
            buf[w++] = cx - (dx0 / len0) * chamfer;
            buf[w++] = cy - (dy0 / len0) * chamfer;
            buf[w++] = cx + (dx1 / len1) * chamfer;
            buf[w++] = cy + (dy1 / len1) * chamfer;
        }
        buf[w++] = pts[(count - 1) * 2];
        buf[w++] = pts[(count - 1) * 2 + 1];
        return w == buf.length ? buf : Arrays.copyOf(buf, w);
    }

    public static float[] simplifyOrthogonal(ObjectList<Point> raw) {
        float[] buf = new float[raw.size() * 2];
        int w = 0;
        for (int i = 0; i < raw.size(); i++) {
            float x = (float) raw.get(i).x();
            float y = (float) raw.get(i).y();
            if (w >= 2 && Math.abs(x - buf[w - 2]) < 0.25f && Math.abs(y - buf[w - 1]) < 0.25f) {
                continue;
            }
            if (w >= 4) {
                float px = buf[w - 4];
                float py = buf[w - 3];
                float cx = buf[w - 2];
                float cy = buf[w - 1];
                boolean sameH = Math.abs(py - cy) < 0.25f && Math.abs(cy - y) < 0.25f;
                boolean sameV = Math.abs(px - cx) < 0.25f && Math.abs(cx - x) < 0.25f;
                if (sameH || sameV) {
                    buf[w - 2] = x;
                    buf[w - 1] = y;
                    continue;
                }
            }
            buf[w++] = x;
            buf[w++] = y;
        }
        return w == buf.length ? buf : Arrays.copyOf(buf, w);
    }
}
