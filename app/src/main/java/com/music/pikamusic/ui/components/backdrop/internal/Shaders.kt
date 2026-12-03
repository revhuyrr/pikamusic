/*
 * Vendored from Kyant0/backdrop v2.0.0 (io.github.kyant0:backdrop)
 * https://github.com/Kyant0/backdrop — Copyright 2025 Kyant0, Apache License 2.0
 *
 * Fast 60fps AGSL optical edge refraction, RGB chromatic dispersion, Fresnel glow,
 * and dual-lobe specular glare inspired by iyinchao/liquid-glass-studio.
 */
package com.music.pikamusic.ui.components.backdrop.internal

import org.intellij.lang.annotations.Language

@Language("AGSL")
private const val RoundedRectSDF = """
float radiusAt(float2 coord, float4 radii) {
    if (coord.x >= 0.0) {
        if (coord.y <= 0.0) return radii.y;
        else return radii.z;
    } else {
        if (coord.y <= 0.0) return radii.x;
        else return radii.w;
    }
}

float sdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    float outside = length(max(cornerCoord, 0.0)) - radius;
    float inside = min(max(cornerCoord.x, cornerCoord.y), 0.0);
    return outside + inside;
}

float2 gradSdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    if (cornerCoord.x >= 0.0 || cornerCoord.y >= 0.0) {
        return sign(coord) * normalize(max(cornerCoord, 0.0));
    } else {
        float gradX = step(cornerCoord.y, cornerCoord.x);
        return sign(coord) * float2(gradX, 1.0 - gradX);
    }
}"""

@Language("AGSL")
internal const val RoundedRectRefractionShaderString = """
uniform shader content;

uniform float2 size;
uniform float2 offset;
uniform float4 cornerRadii;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float depthEffect;

$RoundedRectSDF

// Fast polynomial Snell's-law curve (zero trig, 60fps friendly)
float liquidGlassEdgeFactor(float depth, float thickness) {
    float r = clamp(1.0 - depth / max(thickness, 0.001), 0.0, 1.0);
    float r2 = r * r;
    return r2 * (0.35 + 0.65 * r2);
}

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centeredCoord = (coord + offset) - halfSize;
    float radius = radiusAt(coord, cornerRadii);

    float sd = sdRoundedRect(centeredCoord, halfSize, radius);
    if (-sd >= refractionHeight) {
        return content.eval(coord);
    }
    sd = min(sd, 0.0);

    float d = liquidGlassEdgeFactor(-sd, refractionHeight) * refractionAmount;
    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float2 grad = normalize(gradSdRoundedRect(centeredCoord, halfSize, gradRadius) + depthEffect * normalize(centeredCoord));

    return content.eval(coord + d * grad);
}"""

@Language("AGSL")
internal val RoundedRectRefractionWithDispersionShaderString = """
uniform shader content;

uniform float2 size;
uniform float2 offset;
uniform float4 cornerRadii;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float depthEffect;
uniform float chromaticAberration;

$RoundedRectSDF

// Fast polynomial Snell's-law curve + RGB dispersion from liquid-glass-studio
float liquidGlassEdgeFactor(float depth, float thickness) {
    float r = clamp(1.0 - depth / max(thickness, 0.001), 0.0, 1.0);
    float r2 = r * r;
    return r2 * (0.35 + 0.65 * r2);
}

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centeredCoord = (coord + offset) - halfSize;
    float radius = radiusAt(coord, cornerRadii);

    float sd = sdRoundedRect(centeredCoord, halfSize, radius);
    if (-sd >= refractionHeight) {
        return content.eval(coord);
    }
    sd = min(sd, 0.0);

    float edgeDepth = -sd;
    float d = liquidGlassEdgeFactor(edgeDepth, refractionHeight) * refractionAmount;
    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float2 grad = normalize(gradSdRoundedRect(centeredCoord, halfSize, gradRadius) + depthEffect * normalize(centeredCoord));

    float2 refractedCoord = coord + d * grad;
    float edgeProximity = clamp(1.0 - edgeDepth / max(refractionHeight, 0.001), 0.0, 1.0);
    float dispersionScale = chromaticAberration * (0.45 + 0.55 * abs((centeredCoord.x * centeredCoord.y) / max(halfSize.x * halfSize.y, 1.0)));
    float2 dispersedOffset = d * grad * dispersionScale * 0.65;

    half4 redSample = content.eval(refractedCoord + dispersedOffset);
    half4 greenSample = content.eval(refractedCoord);
    half4 blueSample = content.eval(refractedCoord - dispersedOffset);

    half4 color = half4(
        redSample.r,
        greenSample.g,
        blueSample.b,
        max(greenSample.a, max(redSample.a, blueSample.a))
    );

    float e2 = edgeProximity * edgeProximity;
    float fresnel = e2 * e2 * 0.14;
    color.rgb = clamp(color.rgb + half3(fresnel), half3(0.0), half3(1.0));
    return color;
}"""

@Language("AGSL")
internal const val DefaultHighlightShaderString = """
uniform float2 size;
uniform float4 cornerRadii;
layout(color) uniform half4 color;
uniform float angle;
uniform float falloff;

$RoundedRectSDF

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centeredCoord = coord - halfSize;
    float radius = radiusAt(coord, cornerRadii);

    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float2 grad = gradSdRoundedRect(centeredCoord, halfSize, gradRadius);
    float2 normal = float2(cos(angle), sin(angle));
    float d = dot(grad, normal);

    // Fast dual-lobe specular glare (no trig per pixel)
    float primaryLobe = pow(abs(d), falloff);
    float oppositeLobe = d * d;
    float intensity = clamp(primaryLobe * 0.72 + oppositeLobe * 0.35, 0.0, 1.0);
    return color * intensity;
}"""

@Language("AGSL")
internal const val AmbientHighlightShaderString = """
uniform float2 size;
uniform float4 cornerRadii;
uniform float angle;
uniform float falloff;

$RoundedRectSDF

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centeredCoord = coord - halfSize;
    float radius = radiusAt(coord, cornerRadii);

    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float2 grad = gradSdRoundedRect(centeredCoord, halfSize, gradRadius);
    float2 normal = float2(cos(angle), sin(angle));
    float d = dot(grad, normal);
    float intensity = pow(abs(d), falloff);
    float t = step(0.0, d);
    return half4(t, t, t, 1.0) * intensity;
}"""
