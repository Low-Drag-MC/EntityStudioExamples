package com.lowdragmc.esexamples.vehicle.sim;

import com.lowdragmc.entitystudio.core.curve.RichCurve;

/**
 * The car's curves as the simulation reads them: each authored curve sampled at twenty even steps and read by straight
 * lines between the samples.
 *
 * @implNote Unreal does the same when it fills its simulation's setup: the torque curve into an
 *     {@code FNormalisedGraph} (ChaosWheeledVehicleMovementComponent.h:286-300), the steering curve
 *     (ChaosWheeledVehicleMovementComponent.h:490-502) and a wheel's lateral slip graph (ChaosVehicleWheel.h:365-377)
 *     into an {@code FGraph}, read by {@code FNormalisedGraph::GetValue} and {@code FGraph::EvaluateY}
 *     (VehicleUtility.h:66-83, VehicleUtility.cpp:191-223). The sampling loop steps in float, as Unreal's does, so a
 *     range that does not divide evenly gets the samples Unreal's gets.
 */
public final class Curves {

    /** Unreal's {@code NumSamples}. */
    public static final float SAMPLES = 20f;

    private Curves() {}

    /** A curve of straight segments through {@code (x, y)} pairs, for defaults and tests. */
    public static RichCurve of(float... xy) {
        RichCurve curve = new RichCurve();
        for (int i = 0; i + 1 < xy.length; i += 2) {
            curve.addKey(xy[i], xy[i + 1]);
        }
        return curve;
    }

    /** The largest value the curve's keys reach, or 0 for an empty curve: {@code GetValueRange}'s max. */
    public static float maxValue(RichCurve curve) {
        return curve.isEmpty() ? 0f : curve.valueRange().max();
    }

    /**
     * The curve over 0..{@code maxX}, each sample divided by the curve's largest value: the torque curve's shape, peak
     * 1. Empty when the curve is, or peaks at zero or below.
     */
    public static float[] normalised(RichCurve curve, float maxX) {
        float peak = maxValue(curve);
        if (curve.isEmpty() || peak <= 0f || !(maxX > 0f)) {
            return new float[0];
        }
        float[] xs = sampleTimes(maxX);
        float[] ys = new float[xs.length];
        for (int i = 0; i < xs.length; i++) {
            ys[i] = curve.eval(xs[i]) / peak;
        }
        return ys;
    }

    /**
     * A normalised graph's value at {@code x}: the samples spread evenly over 0..{@code maxX}, scaled by {@code maxY}.
     * {@code FNormalisedGraph::GetValue}; 0 for an empty graph, and the first sample at or below zero, where Unreal
     * reads outside its array.
     */
    public static double normalisedValue(float[] graph, double x, double maxX, double maxY) {
        int n = graph.length;
        if (n == 0) {
            return 0;
        }
        if (n == 1 || !(x > 0)) {
            return graph[0] * maxY;
        }
        double step = maxX / (n - 1);
        int start = (int) (x / step);
        double ramp = (x - start * step) / step;
        double value = start >= n - 1 ? graph[n - 1] : graph[start] * (1 - ramp) + graph[start + 1] * ramp;
        return value * maxY;
    }

    /**
     * The curve sampled over 0..its last key, each sample times {@code scale}: the steering's {@code FGraph}, or a slip
     * graph's. Empty when the curve is, or its last key is at zero or before.
     */
    public static Graph graph(RichCurve curve, float scale) {
        if (curve.isEmpty()) {
            return Graph.EMPTY;
        }
        float maxX = curve.lastKey().time;
        if (!(maxX > 0f)) {
            return Graph.EMPTY;
        }
        float[] xs = sampleTimes(maxX);
        float[] ys = new float[xs.length];
        for (int i = 0; i < xs.length; i++) {
            ys[i] = curve.eval(xs[i]) * scale;
        }
        return new Graph(xs, ys);
    }

    /** Unreal's loop, {@code for (float X = 0; X <= Max; X += Max / NumSamples)}, for a positive max. */
    static float[] sampleTimes(float max) {
        float step = max / SAMPLES;
        int count = 0;
        for (float x = 0f; x <= max; x += step) {
            count++;
        }
        float[] xs = new float[count];
        float x = 0f;
        for (int i = 0; i < count; i++) {
            xs[i] = x;
            x += step;
        }
        return xs;
    }

    /** Samples of a curve and how to read between them: Unreal's {@code FGraph}. */
    public static final class Graph {

        public static final Graph EMPTY = new Graph(new float[0], new float[0]);

        private final float[] xs;
        private final float[] ys;

        Graph(float[] xs, float[] ys) {
            this.xs = xs;
            this.ys = ys;
        }

        public boolean isEmpty() {
            return xs.length == 0;
        }

        /**
         * The value at {@code x}: the end samples outside the range, a straight line between samples inside it; 0 for
         * an empty graph. {@code FGraph::EvaluateY}, its bounds being the first and last sample's x.
         */
        public double evaluateY(double x) {
            int n = xs.length;
            if (n == 0) {
                return 0;
            }
            double minX = xs[0];
            double maxX = xs[n - 1];
            if (n == 1 || x <= minX) {
                return ys[0];
            }
            if (x >= maxX) {
                return ys[n - 1];
            }
            double step = (maxX - minX) / (n - 1);
            int index = (int) ((x - minX) / step);
            if (index >= n - 1) {
                return ys[n - 1];
            }
            double ramp = (x - xs[index]) / step;
            return ys[index] * (1 - ramp) + ys[index + 1] * ramp;
        }
    }
}
