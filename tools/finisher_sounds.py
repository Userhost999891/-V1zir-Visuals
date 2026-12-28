#!/usr/bin/env python3
"""
Makes the sounds of the Kill Effects' finishers (src/main/resources/assets/v1zir/sounds/finisher/*.ogg) from nothing:
every sound is synthesized here (struck bodies as sums of fading tones, filtered noise, gliding tones), nothing is
recorded or sampled. They are mono, so that the game can place them in the world.

    whoosh    something heavy swung through the air
    thud      a body, or a part of one, coming down
    tung      the bat of Tung Tung Tung Sahur: a hollow log struck
    homerun   the blow that sends somebody off: a crack, a boom, the air behind
    charge    power gathering, its highest at 0.47 s
    lift      a body taken off the ground: an airy chord going up
    gate      a small gate of light opening
    shot      a bolt of light fired
    snap      a limb coming off
    burst     a body blown apart
    boom      a large explosion, and blast a smaller one
    poof      a cloud of smoke somebody comes out of or goes in
    gun       a round from a submachine gun
    blow      the smoke blown off a gun's barrel
    plane     a bomber coming in low and passing at 1.2 s
    whistle   a bomb falling for 0.62 s
    run       somebody very fast coming close at 0.6 s
    tap       a sneaker on the ground
    fly       somebody flying off into the distance for 1.1 s
    ting      a star twinkling where they went
    draw      a sword drawn, slash a cut with it, sheath the click as it goes back
    hole      a black hole, 2.7 s long; gulp as it takes a piece; implode as it shuts, 0.24 s long
    rumble    a storm cloud gathering, thunder its lightning striking, zap the current going through a body
    crumble   charcoal falling to pieces, ash a piece of it landing
    freeze    ice growing for a second, crack a crack in it, shatter as it breaks, clink a piece of it landing
    dust      a body carried off by the wind, beginning at 0.62 s
    scan      a television switched off (0.4 s) and the wave that goes out from where it was

Needs numpy and ffmpeg (with libvorbis). Run: python3 tools/finisher_sounds.py [--wav DIR] [--only NAME...]
"""
import argparse
import os
import shutil
import subprocess
import sys
import tempfile
import wave

import numpy as np

from ui_sounds import SR, band, envelope, k_weighted, samples, sine, smooth, swept_noise, times

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'v1zir', 'sounds', 'finisher')
PEAK = 10 ** (-1.0 / 20)
SOUNDS = {}


def sound(loud):
    """Registers a sound: loud is its loudest 50 ms, K-weighted, in dB of full scale."""
    def register(make):
        SOUNDS[make.__name__] = (make, loud)
        return make
    return register


# ---------------------------------------------------------------- building blocks

class Track:
    """Sounds laid over each other in time. It grows to fit."""

    def __init__(self):
        self.out = np.zeros(0)

    def add(self, x, at=0.0, gain=1.0):
        x = np.array(x, dtype=np.float64) * gain
        fade = min(len(x) // 4, samples(0.02))
        if fade > 1:
            x[-fade:] *= 0.5 + 0.5 * np.cos(np.linspace(0.0, np.pi, fade))
        start = samples(at) if at > 0 else 0
        if start + len(x) > len(self.out):
            self.out = np.concatenate([self.out, np.zeros(start + len(x) - len(self.out))])
        self.out[start:start + len(x)] += x
        return self


def drive(x, amount):
    """Pushed into a soft limit, which gives it more body."""
    x = x / (np.max(np.abs(x)) + 1e-12)
    return np.tanh(x * amount) / np.tanh(amount)


def filtered(x, low, high, soft=0.25):
    n = len(x)
    return np.fft.irfft(np.fft.rfft(x) * band(np.fft.rfftfreq(n, 1.0 / SR), low, high, soft), n)


def burst_of(rng, low, high, decay, attack=0.0006, hold=0.0, seconds=None):
    """A burst of noise between two frequencies, its peak about 1."""
    t = times(seconds if seconds is not None else attack + hold + decay * 7.0 + 0.004)
    x = filtered(np.concatenate([rng.standard_normal(len(t)), np.zeros(512)]), low, high)[:len(t)]
    return x / (np.std(x) * 2.6 + 1e-12) * envelope(t, attack, decay, hold)


def drop(f_from, f_to, tau, decay, attack=0.001, seconds=None):
    """A drum's skin: a tone falling from one pitch to another as it fades."""
    t = times(seconds if seconds is not None else decay * 7.0)
    return sine(f_to + (f_from - f_to) * np.exp(-t / tau)) * envelope(t, attack, decay)


def struck(freqs, decays, gains, attack=0.0004, seconds=None, bend=0.0):
    """Something struck: the tones it rings with, each fading at its own pace."""
    t = times(seconds if seconds is not None else max(decays) * 7.0)
    out = np.zeros(len(t))
    for i, (freq, decay, gain) in enumerate(zip(freqs, decays, gains)):
        if freq < 0.45 * SR:
            out += gain * np.sin(2.0 * np.pi * np.cumsum(freq * (1.0 + bend * np.exp(-t / 0.012))) / SR + 0.7 * i) * envelope(t, attack, decay)
    return out


def curve(t, *points):
    """A smooth line through (time, value) points."""
    out = np.full(len(t), float(points[0][1]))
    for (t0, v0), (t1, v1) in zip(points, points[1:]):
        part = (t >= t0) & (t <= t1)
        out[part] = v0 + (v1 - v0) * smooth((t[part] - t0) / (t1 - t0))
        out[t > t1] = v1
    return out


def bumps(rng, seconds, rate):
    """A slow random swell between 0 and 1, about rate times a second."""
    t = times(seconds)
    n = int(seconds * rate) + 3
    values = rng.random(n)
    at = np.minimum(t * rate, n - 2.001)
    i = at.astype(int)
    return values[i] + (values[i + 1] - values[i]) * smooth(at - i)


def wind(rng, seconds, centre, octaves=1.0):
    return swept_noise(rng, seconds, centre, octaves) / 2.6


def outdoors(x, amount=0.16, delays=(0.071, 0.113, 0.187, 0.263)):
    """A few soft echoes, as from the hills around."""
    out = Track().add(x)
    soft = filtered(np.concatenate([x, np.zeros(2048)]), 90.0, 2200.0)
    for i, delay in enumerate(delays):
        out.add(soft, delay, amount * 0.72 ** i)
    return out.out


# ---------------------------------------------------------------- blows and falls

@sound(-14.0)
def whoosh(rng):
    t = times(0.42)
    air = wind(rng, 0.42, lambda s: 320.0 + 1250.0 * np.sin(np.pi * min(1.0, s / 0.4)) ** 1.6, 1.1)
    return Track().add(air * np.sin(np.pi * np.clip(t / 0.42, 0, 1)) ** 2.2).add(filtered(air, 60, 420) * np.sin(np.pi * t / 0.42) ** 2, gain=0.6).out


@sound(-13.0)
def thud(rng):
    mix = Track().add(drop(128, 47, 0.018, 0.075)).add(burst_of(rng, 90, 700, 0.034), gain=0.6).add(burst_of(rng, 700, 3200, 0.009), gain=0.22)
    for i in range(7):
        mix.add(burst_of(rng, 700, 3600, 0.004), 0.035 + 0.16 * rng.random(), 0.09 * rng.random())
    return drive(mix.out, 1.4)


@sound(-10.0)
def tung(rng):
    log = struck((196, 297, 503, 771, 1043, 1490), (0.17, 0.12, 0.07, 0.04, 0.026, 0.015), (1.0, 0.42, 0.5, 0.3, 0.2, 0.12), bend=0.05)
    mix = Track().add(log).add(drop(168, 92, 0.02, 0.13), gain=0.75).add(burst_of(rng, 900, 6000, 0.0045), gain=0.5).add(burst_of(rng, 180, 900, 0.022), gain=0.35)
    return outdoors(drive(mix.out, 1.7), 0.1)


@sound(-9.0)
def homerun(rng):
    crack = struck((640, 1130, 1980, 3150), (0.05, 0.032, 0.02, 0.012), (1.0, 0.7, 0.55, 0.4))
    mix = Track().add(crack, gain=0.75).add(burst_of(rng, 1500, 11000, 0.007), gain=0.8).add(drop(190, 42, 0.04, 0.26), gain=1.0).add(burst_of(rng, 110, 1500, 0.085), gain=0.55)
    t = times(1.0)
    mix.add(wind(rng, 1.0, lambda s: 2600.0 * 0.22 ** min(1.0, s), 1.1) * envelope(t, 0.03, 0.28), 0.02, 0.28)
    return outdoors(drive(mix.out, 1.9), 0.2)


@sound(-9.5)
def boom(rng):
    t = times(2.1)
    low = filtered(rng.standard_normal(len(t)), 24, 300)
    low = low / (np.std(low) * 2.6) * envelope(t, 0.004, 0.42) * (0.65 + 0.35 * bumps(rng, 2.1, 14))
    mix = Track().add(low, gain=1.0).add(drop(118, 31, 0.07, 0.38), gain=1.0).add(burst_of(rng, 280, 3400, 0.13), gain=0.5).add(burst_of(rng, 1500, 10000, 0.012), gain=0.6)
    for i in range(26):
        at = 0.08 + 1.1 * rng.random() ** 1.6
        mix.add(burst_of(rng, 500, 5200, 0.003 + 0.006 * rng.random()), at, 0.13 * np.exp(-at / 0.55) * rng.random())
    return outdoors(drive(mix.out, 2.2), 0.16)


@sound(-11.0)
def blast(rng):
    mix = Track().add(burst_of(rng, 40, 420, 0.17), gain=0.8).add(drop(150, 40, 0.045, 0.2), gain=1.0).add(burst_of(rng, 350, 4200, 0.07), gain=0.6).add(burst_of(rng, 1800, 11000, 0.009), gain=0.6)
    for i in range(14):
        at = 0.05 + 0.6 * rng.random() ** 1.5
        mix.add(burst_of(rng, 700, 5600, 0.004), at, 0.14 * np.exp(-at / 0.3) * rng.random())
    return outdoors(drive(mix.out, 2.0), 0.14)


@sound(-12.0)
def burst(rng):
    mix = Track().add(drop(210, 54, 0.028, 0.13), gain=1.0).add(burst_of(rng, 160, 2600, 0.06), gain=0.7).add(burst_of(rng, 2200, 9500, 0.02), gain=0.3)
    for i in range(18):
        at = 0.05 + 0.5 * rng.random() ** 1.3
        f = 260 * 2 ** (1.7 * rng.random())
        mix.add(drop(f * 1.9, f, 0.006, 0.018), at, 0.2 * np.exp(-at / 0.3)).add(burst_of(rng, 800, 4200, 0.004), at, 0.1 * np.exp(-at / 0.3))
    return drive(mix.out, 1.7)


@sound(-14.5)
def snap(rng):
    mix = Track()
    for at, gain in ((0.0, 0.55), (0.011, 0.8), (0.019, 0.5), (0.034, 0.9), (0.043, 0.4)):
        mix.add(burst_of(rng, 1100, 7500, 0.0022 + 0.002 * rng.random(), 0.0003), at, gain)
    return drive(mix.add(drop(430, 150, 0.014, 0.03), 0.032, 0.9).add(burst_of(rng, 240, 1600, 0.018), 0.032, 0.6).out, 1.5)


# ---------------------------------------------------------------- comings and goings

@sound(-15.5)
def poof(rng):
    mix = Track().add(burst_of(rng, 260, 3600, 0.055, 0.006), gain=0.8).add(burst_of(rng, 140, 900, 0.12, 0.02), 0.01, 0.6)
    t = times(0.12)
    return mix.add(sine(260 + 520 * smooth(t / 0.06)) * envelope(t, 0.004, 0.022, 0.02), gain=0.32).out


@sound(-15.0)
def run(rng):
    seconds = 1.05
    t = times(seconds)
    near = curve(t, (0.0, 0.06), (0.6, 1.0), (1.0, 0.0))
    mix = Track().add(wind(rng, seconds, lambda s: 480.0 + 1900.0 * np.exp(-((s - 0.58) / 0.2) ** 2), 1.2) * near ** 1.5, gain=0.9)
    at, step = 0.03, 0.082
    while at < 0.92:
        gain = 0.5 * float(np.interp(at, t, near))
        mix.add(burst_of(rng, 260, 2600, 0.006), at, gain).add(drop(190, 96, 0.006, 0.022), at, gain * 0.9)
        step = max(0.052, step * 0.94)
        at += step
    return mix.out


@sound(-17.0)
def tap(rng):
    t = times(0.07)
    squeak = sine(1450 + 620 * smooth(t / 0.03)) * envelope(t, 0.004, 0.013)
    return Track().add(burst_of(rng, 320, 2800, 0.0055)).add(drop(185, 92, 0.006, 0.026), gain=0.9).add(squeak, 0.012, 0.13).out


@sound(-15.0)
def fly(rng):
    seconds = 1.2
    t = times(seconds)
    f = curve(t, (0.0, 640), (0.3, 1560), (1.1, 520)) * (1.0 + 0.014 * np.sin(2 * np.pi * 7.5 * t) * smooth(t / 0.3))
    away = curve(t, (0.0, 0.0), (0.05, 1.0), (0.3, 0.8), (1.15, 0.0)) ** 1.3
    tone = sine(f) + 0.1 * sine(3 * f) + 0.05 * sine(2 * f)
    breath = wind(rng, seconds, lambda s: float(np.interp(s, t, f)), 0.5)
    return Track().add(tone * away, gain=0.7).add(breath * away, gain=0.22).out


@sound(-14.0)
def ting(rng):
    mix = Track().add(struck((2637, 5274, 7270, 10400), (0.34, 0.2, 0.1, 0.05), (1.0, 0.34, 0.2, 0.1), 0.001))
    mix.add(struck((3951, 7902, 11000), (0.4, 0.2, 0.06), (0.7, 0.2, 0.08), 0.001), 0.045)
    for i in range(6):
        f = 3951 * 2 ** (rng.integers(0, 8) / 7.0)
        mix.add(struck((f,), (0.09,), (1.0,), 0.002), 0.1 + 0.07 * i, 0.09)
    return mix.out


@sound(-13.0)
def lift(rng):
    seconds = 1.45
    t = times(seconds)
    rise = 2.0 ** curve(t, (0.0, -0.5), (0.95, 0.5))
    shape = curve(t, (0.0, 0.0), (0.12, 0.7), (0.8, 1.0), (1.4, 0.0)) * (0.86 + 0.14 * np.sin(2 * np.pi * 8.5 * t))
    mix = Track()
    for freq, gain in ((196, 0.6), (293.7, 0.5), (440, 0.38), (587.3, 0.22)):
        for detune in (-4, 4):
            f = freq * rise * 2 ** (detune / 1200)
            mix.add((sine(f) + 0.18 * sine(2 * f)) * shape, gain=0.5 * gain)
    mix.add(wind(rng, seconds, lambda s: 600.0 * 4.5 ** min(1.0, s / 0.95), 1.0) * shape, gain=0.34)
    for i in range(12):
        f = 1174.7 * 2 ** (i / 12 * 1.4) * (1.0 + 0.01 * rng.random())
        mix.add(struck((f, 2.76 * f), (0.11, 0.04), (1.0, 0.2), 0.002), 0.1 + 0.07 * i, 0.1)
    return mix.out


@sound(-15.0)
def gate(rng):
    t = times(0.36)
    f = 250 + 470 * smooth(t / 0.1)
    mix = Track().add((sine(f) + 0.35 * sine(1.5 * f) + 0.15 * sine(3 * f)) * envelope(t, 0.012, 0.075, 0.03), gain=0.8)
    mix.add(struck((1480, 2220, 3960), (0.12, 0.09, 0.04), (0.5, 0.35, 0.15), 0.002), 0.07, 0.6)
    return mix.add(wind(rng, 0.36, lambda s: 700.0 * 5.0 ** min(1.0, s / 0.1), 1.0) * envelope(t, 0.03, 0.04, 0.03), gain=0.35).out


# ---------------------------------------------------------------- weapons

@sound(-13.0)
def charge(rng):
    seconds = 0.62
    t = times(seconds)
    grows = np.clip(t / 0.47, 0, 1) ** 1.7 * (1.0 - smooth((t - 0.47) / 0.12))
    f = 150.0 * 6.5 ** np.clip(t / 0.47, 0, 1) ** 1.2
    beat = 0.72 + 0.28 * np.sin(2 * np.pi * np.cumsum(14 + 34 * np.clip(t / 0.47, 0, 1)) / SR)
    tone = sine(f) + 0.4 * sine(1.503 * f) + 0.25 * sine(2.01 * f) + 0.12 * sine(3.02 * f)
    return Track().add(drive(tone, 1.5) * grows * beat, gain=0.7).add(wind(rng, seconds, lambda s: 900.0 * 7.0 ** min(1.0, s / 0.47), 1.1) * grows, gain=0.5).out


@sound(-14.0)
def shot(rng):
    t = times(0.34)
    f = 270 + 2700 * np.exp(-t / 0.032)
    pew = (sine(f) + 0.3 * sine(2 * f) + 0.12 * sine(3.01 * f)) * envelope(t, 0.0008, 0.055)
    mix = Track().add(pew, gain=0.85).add(burst_of(rng, 1800, 10000, 0.009), gain=0.45).add(drop(175, 62, 0.014, 0.06), gain=0.8).add(burst_of(rng, 300, 1800, 0.03), gain=0.25)
    return drive(mix.out, 1.5)


@sound(-12.5)
def gun(rng):
    mix = Track().add(burst_of(rng, 900, 12000, 0.0035, 0.0002), gain=1.0).add(burst_of(rng, 170, 2000, 0.022, 0.0004), gain=0.9).add(drop(250, 74, 0.01, 0.038), gain=1.0)
    mix.add(struck((2870, 4310, 6240), (0.012, 0.009, 0.006), (0.7, 0.5, 0.3)), 0.031, 0.16).add(burst_of(rng, 2500, 8000, 0.002), 0.046, 0.12)
    mix.add(burst_of(rng, 220, 1500, 0.075, 0.01), 0.02, 0.14)
    return drive(mix.out, 2.3)


@sound(-19.0)
def blow(rng):
    t = times(0.62)
    shape = curve(t, (0.0, 0.0), (0.1, 1.0), (0.34, 0.75), (0.6, 0.0))
    return Track().add(wind(rng, 0.62, lambda s: 2300.0 - 900.0 * s, 1.5) * shape, gain=0.8).add(wind(rng, 0.62, lambda s: 1250.0 - 250.0 * s, 0.25) * shape, gain=0.35).out


@sound(-12.5)
def plane(rng):
    seconds = 3.5
    t = times(seconds)
    # Its speed against its distance as it passes: the pitch falls as it goes by.
    along = (t - 1.2) / 0.34
    doppler = 1.0 - 0.17 * along / np.sqrt(1.0 + along ** 2)
    near = 1.0 / np.sqrt(1.0 + along ** 2) * smooth(t / 0.35) * (1.0 - smooth((t - 2.6) / 0.85))
    engine = np.zeros(len(t))
    for detune in (0.0, 0.011, -0.017):
        phase = 2.0 * np.pi * np.cumsum(88.0 * (1.0 + detune) * doppler) / SR
        for k in range(1, 15):
            engine += np.sin(k * phase + k * detune * 90.0) / k ** (0.72 if k % 3 == 0 else 1.05)
    engine *= 0.8 + 0.2 * np.sin(2.0 * np.pi * np.cumsum(29.0 * doppler) / SR)
    air = wind(rng, seconds, lambda s: 900.0 * float(np.interp(s, t, doppler)) + 1500.0 * float(np.interp(s, t, near)), 1.5)
    return drive(Track().add(engine / np.max(np.abs(engine)) * near ** 1.15).add(air * near ** 1.7, gain=0.75).out, 1.5)


@sound(-17.0)
def whistle(rng):
    seconds = 0.68
    t = times(seconds)
    f = curve(t, (0.0, 1850), (0.68, 640)) * (1.0 + 0.004 * np.sin(2 * np.pi * 11 * t))
    shape = curve(t, (0.0, 0.0), (0.08, 0.45), (0.58, 1.0), (0.64, 0.0))
    return Track().add((sine(f) + 0.14 * sine(2 * f) + 0.05 * sine(3 * f)) * shape, gain=0.7).add(wind(rng, seconds, lambda s: float(np.interp(s, t, f)), 0.4) * shape, gain=0.3).out


STEEL = (2350, 3720, 5180, 6890, 8840)


@sound(-16.0)
def draw(rng):
    t = times(0.34)
    scrape = wind(rng, 0.34, lambda s: 2400.0 * 3.2 ** min(1.0, s / 0.24), 0.8) * curve(t, (0.0, 0.0), (0.05, 0.5), (0.22, 1.0), (0.33, 0.0))
    ring = struck(STEEL, (0.24, 0.2, 0.14, 0.1, 0.06), (0.5, 0.7, 0.55, 0.35, 0.2), 0.03, bend=0.01)
    return Track().add(scrape, gain=0.75).add(ring, 0.15, 0.34).out


@sound(-13.5)
def slash(rng):
    t = times(0.26)
    air = wind(rng, 0.26, lambda s: 1700.0 + 5200.0 * np.sin(np.pi * min(1.0, s / 0.16)) ** 1.4, 0.9) * curve(t, (0.0, 0.0), (0.035, 1.0), (0.09, 0.55), (0.24, 0.0))
    ring = struck(STEEL, (0.08, 0.07, 0.05, 0.035, 0.025), (0.4, 0.6, 0.5, 0.35, 0.2), 0.004)
    return Track().add(air, gain=0.95).add(filtered(air, 200, 1500), gain=0.5).add(ring, 0.03, 0.2).add(burst_of(rng, 250, 1600, 0.014), 0.035, 0.35).out


@sound(-12.5)
def sheath(rng):
    t = times(0.07)
    mix = Track().add(wind(rng, 0.07, lambda s: 6000.0 - 30000.0 * s, 0.7) * curve(t, (0.0, 0.2), (0.03, 1.0), (0.06, 0.0)), gain=0.35)
    mix.add(struck((930, 2080, 3570), (0.026, 0.02, 0.012), (1.0, 0.7, 0.5)), 0.035, 0.8).add(burst_of(rng, 1600, 9500, 0.003), 0.035, 0.7)
    return mix.add(struck(STEEL, (0.42, 0.36, 0.26, 0.16, 0.09), (0.5, 0.7, 0.5, 0.3, 0.15), 0.002), 0.036, 0.3).add(drop(140, 60, 0.02, 0.06), 0.035, 0.5).out


# ---------------------------------------------------------------- the black hole

@sound(-14.0)
def hole(rng):
    seconds = 2.75
    t = times(seconds)
    swell = curve(t, (0.0, 0.0), (0.25, 0.45), (1.0, 0.55), (2.6, 1.0), (2.74, 0.0))
    throb = 0.72 + 0.28 * np.sin(2 * np.pi * np.cumsum(3.0 + 8.0 * np.clip(t / 2.6, 0, 1) ** 2) / SR)
    deep = sine(np.full(len(t), 55.0)) + 0.8 * sine(np.full(len(t), 55.7)) + 0.6 * sine(82.4 * (1.0 + 0.006 * np.sin(2 * np.pi * 0.7 * t))) + 0.3 * sine(np.full(len(t), 116.5))
    mix = Track().add(drive(deep, 2.4) * swell * throb, gain=0.8)
    mix.add(wind(rng, seconds, lambda s: 330.0 * 2.0 ** (1.1 * np.sin(2 * np.pi * (0.35 * s + 0.12 * s * s)) + 0.35 * s), 0.7) * swell * (0.6 + 0.4 * throb), gain=0.55)
    o = times(0.5)
    return mix.add(sine(58 + 230 * smooth(o / 0.3)) * envelope(o, 0.03, 0.09, 0.12), 0.06, 0.6).out


@sound(-15.0)
def gulp(rng):
    t = times(0.24)
    f = curve(t, (0.0, 520), (0.07, 165), (0.15, 360), (0.24, 420))
    return drive(Track().add((sine(f) + 0.25 * sine(2 * f)) * curve(t, (0.0, 0.0), (0.012, 1.0), (0.075, 0.55), (0.12, 0.9), (0.22, 0.0))).add(burst_of(rng, 300, 1800, 0.012), gain=0.16).out, 1.3)


@sound(-13.0)
def implode(rng):
    t = times(0.28)
    grows = np.clip(t / 0.235, 0, 1) ** 2.6 * (1.0 - smooth((t - 0.235) / 0.03))
    return Track().add(wind(rng, 0.28, lambda s: 350.0 * 13.0 ** min(1.0, s / 0.235), 1.4) * grows, gain=0.9).add(sine(80.0 * 7.0 ** np.clip(t / 0.235, 0, 1)) * grows, gain=0.6).out


# ---------------------------------------------------------------- the storm

@sound(-16.0)
def rumble(rng):
    seconds = 1.7
    t = times(seconds)
    shape = curve(t, (0.0, 0.0), (0.5, 1.0), (0.9, 0.7), (1.68, 0.0)) * (0.35 + 0.65 * bumps(rng, seconds, 9))
    low = filtered(rng.standard_normal(len(t)), 38, 210)
    mid = filtered(rng.standard_normal(len(t)), 200, 700)
    return drive(Track().add(low / (np.std(low) * 2.6) * shape).add(mid / (np.std(mid) * 2.6) * shape * bumps(rng, seconds, 16), gain=0.22).out, 1.6)


@sound(-9.5)
def thunder(rng):
    seconds = 2.3
    t = times(seconds)
    mix = Track().add(burst_of(rng, 1100, 13000, 0.011, 0.0003), gain=0.9).add(burst_of(rng, 120, 2400, 0.09), gain=0.9).add(drop(150, 36, 0.05, 0.3), gain=0.9)
    # The tearing just behind the crack.
    for i in range(24):
        at = 0.004 + 0.16 * rng.random() ** 1.4
        mix.add(burst_of(rng, 900, 9000, 0.0018 + 0.004 * rng.random(), 0.0003), at, 0.65 * np.exp(-at / 0.08) * (0.4 + 0.6 * rng.random()))
    low = filtered(rng.standard_normal(len(t)), 30, 320)
    mix.add(low / (np.std(low) * 2.6) * envelope(t, 0.05, 0.62) * (0.35 + 0.65 * bumps(rng, seconds, 8)), gain=0.85)
    return outdoors(drive(mix.out, 2.3), 0.14, (0.093, 0.171, 0.29, 0.43))


@sound(-14.5)
def zap(rng):
    seconds = 0.56
    t = times(seconds)
    shape = curve(t, (0.0, 0.0), (0.006, 1.0), (0.4, 0.8), (0.55, 0.0))
    phase = 2 * np.pi * np.cumsum(np.full(len(t), 104.0) * (1.0 + 0.05 * bumps(rng, seconds, 40))) / SR
    buzz = sum(np.sin(k * phase) / k ** 0.75 for k in range(1, 34, 2))
    gate_ = (bumps(rng, seconds, 58) > 0.36).astype(float)
    gate_ = np.convolve(gate_, np.hanning(96) / np.sum(np.hanning(96)), 'same')
    hiss = filtered(rng.standard_normal(len(t)), 2400, 11000)
    mix = Track().add(buzz / np.max(np.abs(buzz)) * shape * (0.25 + 0.75 * gate_), gain=0.8).add(hiss / (np.std(hiss) * 2.6) * shape * gate_, gain=0.5)
    for i in range(16):
        mix.add(burst_of(rng, 1800, 12000, 0.0016, 0.0002), 0.5 * rng.random(), 0.5 * rng.random())
    return drive(mix.out, 1.6)


@sound(-15.0)
def crumble(rng):
    mix = Track()
    for i in range(110):
        at = 0.95 * rng.random() ** 1.45
        low = 350 * 2 ** (2.2 * rng.random())
        mix.add(burst_of(rng, low, low * 5, 0.0015 + 0.007 * rng.random() ** 2, 0.0004), at, (0.2 + 0.8 * rng.random() ** 2) * np.exp(-at / 0.55))
    for i in range(6):
        at = 0.04 + 0.6 * rng.random()
        mix.add(drop(170, 78, 0.012, 0.04), at, 0.5 * np.exp(-at / 0.5))
    t = times(1.1)
    return mix.add(wind(rng, 1.1, lambda s: 4600.0 - 1500.0 * s, 1.4) * curve(t, (0.0, 0.0), (0.12, 1.0), (1.05, 0.0)), gain=0.13).out


@sound(-20.0)
def ash(rng):
    return Track().add(burst_of(rng, 520, 3800, 0.005)).add(struck((790, 1310, 2140), (0.014, 0.01, 0.007), (0.7, 0.5, 0.3)), gain=0.5).add(burst_of(rng, 900, 4500, 0.004), 0.018, 0.3).out


# ---------------------------------------------------------------- ice

@sound(-15.0)
def freeze(rng):
    seconds = 1.35
    t = times(seconds)
    grows = curve(t, (0.0, 0.0), (0.18, 0.25), (0.95, 1.0), (1.3, 0.0))
    mix = Track().add(wind(rng, seconds, lambda s: 1500.0 * 3.4 ** min(1.0, s / 1.0), 1.1) * grows, gain=0.3)
    for i in range(130):
        at = 0.12 + 0.88 * rng.random() ** 0.75
        low = 2600 * 2 ** (1.5 * rng.random())
        mix.add(burst_of(rng, low, min(low * 2.6, 15000), 0.0008 + 0.0022 * rng.random(), 0.0002), at, (0.15 + 0.5 * rng.random() ** 2) * (0.35 + 0.65 * at))
    for i in range(20):
        at = 0.15 + 0.85 * (i + rng.random()) / 20
        f = 1760 * 2 ** (1.5 * at + 0.35 * rng.random())
        mix.add(struck((f, 2.76 * f, 5.4 * f), (0.075, 0.04, 0.015), (1.0, 0.35, 0.12), 0.001), at, 0.16 + 0.12 * at)
    return mix.add(struck((2093, 3136, 5870, 8800), (0.17, 0.13, 0.06, 0.03), (0.8, 0.6, 0.3, 0.15), 0.001), 1.0, 0.42).out


@sound(-14.0)
def crack(rng):
    mix = Track()
    for at, gain in ((0.0, 1.0), (0.009, 0.5), (0.021, 0.85), (0.036, 0.4), (0.055, 0.6), (0.082, 0.25)):
        mix.add(burst_of(rng, 2100, 13000, 0.0014 + 0.002 * rng.random(), 0.0002), at, gain)
        f = 1650 * 2 ** (0.9 * rng.random())
        mix.add(struck((f, 1.63 * f, 2.71 * f), (0.035, 0.026, 0.014), (0.8, 0.6, 0.4)), at, 0.45 * gain)
    return drive(mix.add(drop(330, 120, 0.007, 0.024), gain=0.75).out, 1.4)


@sound(-11.0)
def shatter(rng):
    mix = Track().add(burst_of(rng, 2600, 14500, 0.034, 0.0004), gain=0.85).add(burst_of(rng, 320, 2600, 0.028), gain=0.6).add(drop(230, 68, 0.02, 0.075), gain=0.8)
    for i in range(95):
        at = 0.004 + min(1.15, rng.exponential(0.23))
        f = 2100 * 2 ** (2.0 * rng.random())
        life = 0.012 + 0.085 * rng.random() ** 2
        mix.add(struck((f, 1.58 * f, 2.62 * f), (life, life * 0.7, life * 0.4), (1.0, 0.5, 0.25), 0.0003), at, (0.1 + 0.34 * rng.random() ** 2) * np.exp(-at / 0.5))
        if i % 2 == 0:
            mix.add(burst_of(rng, 3000, 13000, 0.0015, 0.0002), at, 0.3 * np.exp(-at / 0.35) * rng.random())
    return drive(mix.out, 1.5)


@sound(-19.0)
def clink(rng):
    return Track().add(struck((3310, 5470, 8240, 11200), (0.06, 0.045, 0.025, 0.012), (1.0, 0.6, 0.4, 0.2), 0.0003)).add(burst_of(rng, 2800, 12000, 0.0012, 0.0002), gain=0.4).add(struck((3890, 6420), (0.03, 0.02), (1.0, 0.5), 0.0003), 0.052, 0.35).out


# ---------------------------------------------------------------- dust and the wave

@sound(-17.5)
def dust(rng):
    seconds = 3.3
    t = times(seconds)
    shape = curve(t, (0.0, 0.0), (0.5, 0.06), (1.15, 1.0), (2.1, 0.8), (3.25, 0.0))
    # Sand: a hiss made of many small grains, thinner and thicker as the wind comes and goes.
    grain = np.zeros(len(t))
    where = rng.integers(0, len(t), 70000)
    np.add.at(grain, where, rng.standard_normal(70000) * rng.random(70000))
    grain = filtered(grain, 2300, 10500, 0.5)
    mix = Track().add(grain / (np.std(grain) * 3.0) * shape * (0.55 + 0.45 * bumps(rng, seconds, 5)), gain=0.75)
    mix.add(wind(rng, seconds, lambda s: 620.0 + 420.0 * np.sin(2.1 * s) + 260.0 * s, 1.0) * shape, gain=0.5)
    sigh = 392.0 * 2.0 ** curve(t, (0.6, 0.0), (2.8, -0.6))
    return mix.add((sine(sigh) + 0.6 * sine(1.498 * sigh)) * shape * (0.8 + 0.2 * np.sin(2 * np.pi * 5.2 * t)), gain=0.09).out


@sound(-11.5)
def scan(rng):
    t = times(0.42)
    off = sine(260 + 3300 * np.exp(-t / 0.1)) * curve(t, (0.0, 0.0), (0.004, 1.0), (0.3, 0.6), (0.4, 0.0))
    mix = Track().add(burst_of(rng, 1500, 9000, 0.004, 0.0003), gain=0.5).add(off, gain=0.32).add(wind(rng, 0.42, lambda s: 6500.0 * 0.12 ** min(1.0, s / 0.4), 0.8) * curve(t, (0.0, 0.3), (0.3, 1.0), (0.4, 0.0)), gain=0.25)
    mix.add(drop(260, 46, 0.03, 0.17), 0.4, 1.0).add(burst_of(rng, 900, 8000, 0.012), 0.4, 0.5)
    w = times(1.1)
    shape = envelope(w, 0.02, 0.3)
    mix.add(wind(rng, 1.1, lambda s: 520.0 * 7.5 ** min(1.0, s / 0.9), 0.9) * shape, 0.4, 0.5)
    f = 430.0 * 3.0 ** np.clip(w / 0.9, 0, 1)
    return mix.add((sine(f) + 0.4 * sine(1.5 * f)) * shape * (0.7 + 0.3 * np.sin(2 * np.pi * 21 * w)), 0.4, 0.2).out


# ---------------------------------------------------------------- loudness, files

def loudness(x):
    """The loudest 50 ms, K-weighted, in dB of full scale."""
    heard = k_weighted(np.concatenate([x, np.zeros(samples(0.06))]))
    window = samples(0.05)
    sums = np.concatenate([[0.0], np.cumsum(heard ** 2)])
    starts = np.arange(0, len(heard) - window, samples(0.005))
    return 10.0 * np.log10(np.max(sums[starts + window] - sums[starts]) / window + 1e-20)


def finish(x, target):
    """Without a step at its start and what it has under 25 Hz, cut where it has faded to nothing, and as loud as asked for; its highest peaks are rounded off for that."""
    x = np.concatenate([np.zeros(48), x, np.zeros(480)])
    x = filtered(x, 25.0, 17000.0, 0.15)
    level = np.abs(x)
    loud = np.nonzero(level > np.max(level) * 10 ** (-60 / 20))[0]
    x = x[max(0, loud[0] - 24):loud[-1] + samples(0.012)]
    fade = min(len(x) // 4, samples(0.025))
    x[-fade:] *= np.linspace(1.0, 0.0, fade) ** 2
    x[:24] *= np.linspace(0.0, 1.0, 24)
    gain = 10 ** ((target - loudness(x)) / 20)
    for _ in range(12):
        y = np.tanh(x * gain / PEAK) * PEAK
        gain *= 10 ** (np.clip(target - loudness(y), -3, 1.5) / 20)
        if np.max(np.abs(x)) * gain > PEAK * 3.2:
            gain = PEAK * 3.2 / np.max(np.abs(x))
    return np.tanh(x * gain / PEAK) * PEAK


def main():
    parser = argparse.ArgumentParser(description=__doc__.strip().splitlines()[0])
    parser.add_argument('--wav', help='a folder to keep the WAV files in as well')
    parser.add_argument('--only', nargs='*', help='only these sounds')
    args = parser.parse_args()
    if shutil.which('ffmpeg') is None:
        sys.exit('ffmpeg is needed to write the OGG files')
    os.makedirs(OUT, exist_ok=True)
    if args.wav:
        os.makedirs(args.wav, exist_ok=True)
    with tempfile.TemporaryDirectory() as temp:
        for index, (name, (make, target)) in enumerate(SOUNDS.items()):
            if args.only and name not in args.only:
                continue
            x = finish(make(np.random.default_rng(4000 + index)), target)
            path = os.path.join(args.wav or temp, name + '.wav')
            with wave.open(path, 'wb') as out:
                out.setnchannels(1)
                out.setsampwidth(2)
                out.setframerate(SR)
                out.writeframes(np.round(x * 32767.0).astype('<i2').tobytes())
            subprocess.run(['ffmpeg', '-v', 'error', '-y', '-i', path, '-c:a', 'libvorbis', '-q:a', '5', '-map_metadata', '-1', '-fflags', '+bitexact', '-flags:a', '+bitexact',
                            os.path.join(OUT, name + '.ogg')], check=True)
            got = loudness(x)
            print(f'{name:9s} {len(x) / SR:5.2f} s  peak {20 * np.log10(np.max(np.abs(x))):5.1f} dB  loudness {got:6.1f}' + ('' if abs(got - target) < 0.6 else f'  (wanted {target})'))


if __name__ == '__main__':
    main()
