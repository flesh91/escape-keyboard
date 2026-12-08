# Measures how well the keyboard corrects typing, offline, with its own native engine.
#
# Takes sentences (one per line), types every sampled word the way a thumb does on the
# 4-row phone layout of the language (touch points scattered around the key centres, with
# the nearby-key codes ProximityKeyDetector sends), puts in one typing error, and replays
# what Suggest.getSuggestions() and LatinIME.showSuggestions() do with the result: the
# bigrams of the previous word at the first letter (when enabled), the main dictionary's
# words with the bigram multiplier, haveSufficientCommonality() ("normal"), and the word a
# space commits. User and contacts dictionaries are empty, as on a fresh install.
#
# Build the engine first (see evalserver.cpp), then:
#   python3 tools/dict/evaluate.py --server /tmp/evalserver --lang uk \
#       --dict app/src/main/res/raw-uk/main.dict --sentences uk.txt [--words 5000]
# The defaults are the keyboard as it is; --legacy is the keyboard before 1.1.1 (no word
# pairs, no missed/extra/swapped letter search, no correction of rare valid words, the
# letters-in-common check one way). Several --dict and --mode runs on the same seed type
# exactly the same touches, so their numbers compare directly.
import argparse, os, random, subprocess, sys
from collections import Counter

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import bigrams

# Letter rows of the 4-row layouts (res/xml-uk, xml-ru, xml/kbd_qwerty.xml): letters and
# where the row's first key starts, in key widths of a 10-key row
LAYOUTS = {
    "uk": [("йцукенгшщзхї", 0.0, 10 / 12), ("фівапролджє", 0.0, 10 / 11), ("ячсмитьбю", 1.175, 0.85)],
    "ru": [("йцукенгшщзхъ", 0.0, 10 / 12), ("фывапролджэ", 0.0, 10 / 11), ("ячсмитьбю", 1.175, 0.85)],
    "en": [("qwertyuiop", 0.0, 1.0), ("asdfghjkl", 0.5, 1.0), ("zxcvbnm", 1.5, 1.0)],
}
KEY_HEIGHT = 1.45      # in widths of a 10-key row key: a portrait phone keyboard
SIGMA_X, SIGMA_Y = 0.17, 0.13  # touch scatter, in the key's own width / height
MISS_SCATTER = 2.0  # a touch that misses its key: the same scatter this many times wider,
                    # kept when it lands on another letter (so mostly just over the border)
MAX_NEARBY_KEYS = 12
# Mix of single errors (shares): a touch on a neighbouring key, a missed letter, an extra
# neighbouring letter, two letters swapped, a doubled letter
ERRORS = [("neighbour", 0.55), ("omission", 0.17), ("insertion", 0.12), ("transposition", 0.10),
          ("double", 0.06)]


class Keyboard:
    def __init__(self, lang):
        self.keys = {}  # letter -> (centre x, centre y, width)
        for r, (letters, start, width) in enumerate(LAYOUTS[lang]):
            for i, c in enumerate(letters):
                self.keys[c] = (start + (i + 0.5) * width, (r + 0.5) * KEY_HEIGHT, width)
        dims = [min(w, KEY_HEIGHT) for _, _, w in self.keys.values()]
        # LatinKeyboardBaseView.computeProximityThreshold(): 1.4 average key sizes
        self.threshold2 = (1.4 * sum(dims) / len(dims)) ** 2

    def key_at(self, x, y):
        for c, (kx, ky, w) in self.keys.items():
            if abs(x - kx) <= w / 2 and abs(y - ky) <= KEY_HEIGHT / 2:
                return c
        return None

    def touch(self, rnd, c, inside=True):
        """A touch aimed at c: (x, y); inside=True keeps it on c (an error-free tap)."""
        kx, ky, w = self.keys[c]
        while True:
            x = kx + rnd.gauss(0, SIGMA_X * w)
            y = ky + rnd.gauss(0, SIGMA_Y * KEY_HEIGHT)
            if not inside or self.key_at(x, y) == c:
                return x, y

    def miss(self, rnd, c):
        """A touch aimed at c that landed on another letter: (x, y)."""
        kx, ky, w = self.keys[c]
        while True:
            x = kx + rnd.gauss(0, MISS_SCATTER * SIGMA_X * w)
            y = ky + rnd.gauss(0, MISS_SCATTER * SIGMA_Y * KEY_HEIGHT)
            landed = self.key_at(x, y)
            if landed is not None and landed != c:
                return x, y

    def codes(self, x, y):
        """ProximityKeyDetector: the key under the touch, then the keys within the threshold,
        nearest first (WordComposer puts the typed one first)."""
        typed = self.key_at(x, y)
        near = []
        for c, (kx, ky, _) in self.keys.items():
            d = (kx - x) ** 2 + (ky - y) ** 2
            if d < self.threshold2 or c == typed:
                near.append((0 if c == typed else d, c))
        near.sort()
        return typed, [c for _, c in near][:MAX_NEARBY_KEYS]


def type_word(kb, rnd, word, error):
    """Touches for word with the given error: [(typed letter, [codes])]."""
    letters = list(word)
    plan = [(c, False) for c in letters]  # (aimed letter, misses it)
    typable = [i for i, c in enumerate(letters) if c in kb.keys]
    if error == "neighbour" and typable:
        i = rnd.choice(typable)
        plan[i] = (letters[i], True)
    elif error == "omission" and len(letters) > 2:
        del plan[rnd.randrange(len(letters))]
    elif error == "insertion" and typable:
        i = rnd.choice(typable)  # the finger also brushes a key next to the letter
        plan.insert(i + rnd.randrange(2), (letters[i], True))
    elif error == "transposition" and len(letters) > 2:
        i = rnd.randrange(len(letters) - 1)
        plan[i], plan[i + 1] = plan[i + 1], plan[i]
    elif error == "double" and typable:
        i = rnd.choice(typable)
        plan.insert(i, (letters[i], False))
    out = []
    for aimed, misses in plan:
        if aimed not in kb.keys:  # apostrophe, hyphen: typed exactly
            out.append((aimed, [aimed]))
            continue
        x, y = kb.miss(rnd, aimed) if misses else kb.touch(rnd, aimed)
        out.append(kb.codes(x, y))
    return out


class Engine:
    def __init__(self, server, dictionary, options=()):
        self.p = subprocess.Popen([server, dictionary, *options], stdin=subprocess.PIPE,
                                  stdout=subprocess.PIPE, text=True, encoding="utf-8", bufsize=1)
        self.valid_cache = {}
        self.freqs = {}

    def freq(self, w):
        """Dictionary::getWordFrequency(): 0..255, -1 if the dictionary lacks the word."""
        if w not in self.freqs:
            self.freqs[w] = int(self.ask("F\t" + w))
        return self.freqs[w]

    def ask(self, line):
        self.p.stdin.write(line + "\n")
        self.p.stdin.flush()
        return self.p.stdout.readline().rstrip("\n")

    @staticmethod
    def words(answer):
        out = []
        for item in answer.split("\t") if answer else []:
            w, f = item.rsplit("/", 1)
            out.append((w, int(f)))
        return out

    def valid(self, w):
        if w not in self.valid_cache:
            self.valid_cache[w] = self.ask("V\t" + w) == "1"
        return self.valid_cache[w]

    def bigrams(self, prev, first_codes):
        return self.words(self.ask("B\t%s\t%s" % (prev, ",".join(str(ord(c)) for c in first_codes))))

    def suggestions(self, touches):
        return self.words(self.ask("W\t" + "\t".join(
            ",".join(str(ord(c)) for c in codes) for _, codes in touches)))


# Also count the letters that match when the user typed one letter too many (before 1.1.1
# only the shift the other way, a missed letter, counted)
COMMON_BOTH_WAYS = True


def common_enough(original, suggestion):
    """Suggest.haveSufficientCommonality(), "normal" strength."""
    n = min(len(original), len(suggestion))
    if n <= 2:
        return True
    matching = less = more = 0
    for i in range(n):
        o, s = original[i].lower(), suggestion[i].lower()
        if o == s:
            matching += 1
            less += 1
            more += 1
        else:
            if i + 1 < len(suggestion) and o == suggestion[i + 1].lower():
                less += 1
            if COMMON_BOTH_WAYS and i + 1 < len(original) and original[i + 1].lower() == s:
                more += 1
    matching = max(matching, less, more)
    return matching >= 2 if n <= 4 else matching > n // 2


BIGRAM_MIN, BIGRAM_MAX = 1.2, 1.5  # Suggest.BIGRAM_MULTIPLIER_MIN / _MAX
# A typed word that is in the dictionary still gets corrected when the first suggestion is at
# most REALWORD_LENGTH letters longer or shorter and has a dictionary frequency at least
# REALWORD_STEPS steps higher, 45 more if the previous word's pairs have it (45 steps: about
# 10 times more frequent): Suggest.isLikelyTypoOfAWord(). None: never (before 1.1.1).
# A typed word the previous word's pairs have gets the 45 too.
REALWORD_STEPS = 100
REALWORD_LENGTH = 0


def suggest(engine, touches, prev, use_bigrams, max_suggestions=12):
    """(strip without the typed word, committed word) the way the keyboard does it."""
    typed = "".join(t for t, _ in touches)
    bigram = {}
    if use_bigrams and prev:
        # The previous word as committed: in the dictionary's spelling (i -> I, i'm -> I'm)
        p = prev.lower()
        if not engine.valid(p):
            for form in (p.capitalize(), "I" + p[1:] if p.startswith("i") else p):
                if engine.valid(form):
                    p = form
                    break
        for w, f in engine.bigrams(p, touches[0][1]):
            bigram.setdefault(w.lower(), f)
    ranked = []  # (priority, word)
    for w, f in engine.suggestions(touches):
        if w.lower() in bigram:  # Suggest.searchBigramSuggestion(): case aside
            f = round(f * (bigram[w.lower()] / 127 * (BIGRAM_MAX - BIGRAM_MIN) + BIGRAM_MIN))
        ranked.append((f, w))
    have_correction = len(ranked) > 0
    ranked.sort(key=lambda fw: (-fw[0], len(fw[1])))
    strip = []
    for _, w in ranked[:max_suggestions]:
        if w != typed and w not in strip:
            strip.append(w)
    if strip and not common_enough(typed.lower(), strip[0]):
        have_correction = False
    typed_valid = engine.valid(typed) or engine.valid(typed.lower())
    correction = have_correction or typed_valid
    committed = strip[0] if correction and not typed_valid and strip else typed
    if REALWORD_STEPS is not None and typed_valid and have_correction and strip \
            and abs(len(strip[0]) - len(typed)) <= REALWORD_LENGTH:
        f_typed = engine.freq(typed)
        if f_typed < 0:
            f_typed = engine.freq(typed.lower())
        f_best = engine.freq(strip[0])
        if f_best < 0:
            f_best = engine.freq(strip[0].lower())
        if strip[0].lower() in bigram:
            f_best += 45  # the previous word backs it
        if f_typed > 0 and typed.lower() in bigram:
            f_typed += 45
        # Frequency 0: kept valid on purpose (swear words, the other language), never corrected
        if f_typed > 0 and f_best >= 0 and f_best - f_typed >= REALWORD_STEPS:
            committed = strip[0]
    return strip, committed, typed_valid


def sentences_words(path, lang):
    """Lists of (previous word or None, word) per sentence, the previous word being there
    only when the keyboard would see it (bigrams.pairs_in: plain spaces in between)."""
    alphabet = bigrams.ALPHABETS[lang]
    with open(path, encoding="utf-8") as f:
        for line in f:
            out = []
            prev = None
            for token in line.translate(bigrams.APOSTROPHES).split():
                word = bigrams.EDGE.sub("", token).lower()
                ok = bool(word) and bigrams.WORD.fullmatch(word) is not None \
                    and set(word) <= alphabet
                if ok:
                    out.append((prev, word))
                prev = token.lower() if ok and token.lower() == word else None
            if out:
                yield out


def main():
    global BIGRAM_MIN, BIGRAM_MAX, REALWORD_STEPS, REALWORD_LENGTH, COMMON_BOTH_WAYS
    ap = argparse.ArgumentParser()
    ap.add_argument("--server", required=True)
    ap.add_argument("--lang", required=True, choices=sorted(LAYOUTS))
    ap.add_argument("--dict", required=True, action="append")
    ap.add_argument("--sentences", required=True)
    ap.add_argument("--words", type=int, default=5000)
    ap.add_argument("--seed", type=int, default=1)
    ap.add_argument("--mode", choices=["off", "on", "both"], default="on",
                    help="word pairs on (the keyboard), off, or both runs per dictionary")
    ap.add_argument("--multiplier", default="1.2,1.5", help="the bigram multiplier range")
    ap.add_argument("--realword", type=int, default=REALWORD_STEPS,
                    help="REALWORD_STEPS (-1: never correct a valid word)")
    ap.add_argument("--realword-length", type=int, default=0, help="REALWORD_LENGTH")
    ap.add_argument("--common-one-way", action="store_true",
                    help="the letters-in-common check before 1.1.1")
    ap.add_argument("--legacy", action="store_true",
                    help="the keyboard before 1.1.1: --mode off --realword -1 "
                         "--common-one-way --engine noedits")
    ap.add_argument("--engine", action="append", default=[],
                    help="evalserver options (noedits, penalty=N); repeat to compare engines")
    ap.add_argument("--errors", default="", help="only these error types, comma separated")
    args = ap.parse_args()

    rnd = random.Random(args.seed)
    kb = Keyboard(args.lang)
    if args.legacy:
        args.mode, args.realword, args.common_one_way = "off", -1, True
        args.engine = ["noedits"]
    REALWORD_STEPS = None if args.realword is not None and args.realword < 0 else args.realword
    REALWORD_LENGTH = args.realword_length
    COMMON_BOTH_WAYS = not args.common_one_way
    BIGRAM_MIN, BIGRAM_MAX = (float(x) for x in args.multiplier.split(","))
    pool = []
    for sentence in sentences_words(args.sentences, args.lang):
        pool += [(prev, w) for prev, w in sentence if len(w) >= 2]
    rnd.shuffle(pool)
    sample = pool[:args.words]
    kinds = [k for k, _ in ERRORS]
    weights = [s for _, s in ERRORS]
    if args.errors:
        keep = args.errors.split(",")
        kinds, weights = zip(*[(k, s) for k, s in ERRORS if k in keep])
    cases = []
    for prev, w in sample:
        error = rnd.choices(kinds, weights)[0]
        seed = rnd.randrange(1 << 30)
        cases.append((prev, w, error, seed))

    runs = []
    for opts in args.engine or [""]:
        for d in args.dict:
            if args.mode in ("off", "both"):
                runs.append((d, False, opts))
            if args.mode in ("on", "both"):
                runs.append((d, True, opts))
    print(f"{args.lang}: {len(cases)} words from {len(pool)}, "
          f"{sum(p is not None for p, _, _, _ in cases) / len(cases):.0%} with a previous word; "
          f"multiplier {BIGRAM_MIN}..{BIGRAM_MAX}; errors: "
          + ", ".join(f"{k} {s:.0%}" for k, s in zip(kinds, weights)))
    header = f"{'dictionary':40} {'engine':>10} {'bigr':>4} {'OOV':>6} {'fixed':>7} {'top1':>6} {'top3':>6} " \
             f"{'realw':>6} {'clean ok':>9} {'broken':>7}"
    print(header)
    for d, use_bigrams, opts in runs:
        engine = Engine(args.server, d, [o for o in opts.split(",") if o])
        st = Counter()
        by_error = Counter()
        by_error_ok = Counter()
        for prev, w, error, seed in cases:
            r = random.Random(seed)
            in_dict = engine.valid(w) or engine.valid(w.capitalize()) \
                or engine.valid("I" + w[1:])
            st["oov"] += not in_dict
            # 1. the word typed with one error
            touches = type_word(kb, r, w, error)
            typed = "".join(t for t, _ in touches)
            if typed == w:
                st["same"] += 1
            else:
                strip, committed, typed_valid = suggest(engine, touches, prev, use_bigrams)
                st["typo"] += 1
                if typed_valid:
                    st["realword"] += 1
                # Case aside: the dictionary capitalises some words (English, I'm)
                ok = committed.lower() == w
                st["fixed"] += ok
                st["top1"] += bool(strip) and strip[0].lower() == w
                st["top3"] += w in [s.lower() for s in strip[:3]]
                by_error[error] += 1
                by_error_ok[error] += ok
            # 2. the same word typed without errors: does the space keep it?
            touches = type_word(kb, r, w, None)
            _, committed, _ = suggest(engine, touches, prev, use_bigrams)
            st["clean"] += 1
            st["clean_ok"] += committed.lower() == w
        engine.p.stdin.close()
        t = max(st["typo"], 1)
        name = d if len(d) <= 40 else "…" + d[-39:]
        print(f"{name:40} {opts or 'default':>10} {'on' if use_bigrams else 'off':>4} {st['oov'] / len(cases):6.1%} "
              f"{st['fixed'] / t:7.1%} {st['top1'] / t:6.1%} {st['top3'] / t:6.1%} "
              f"{st['realword'] / t:6.1%} {st['clean_ok'] / st['clean']:9.1%} "
              f"{1 - st['clean_ok'] / st['clean']:7.1%}")
        print("    fixed by error: " + ", ".join(
            f"{k} {by_error_ok[k] / max(by_error[k], 1):.0%} ({by_error[k]})" for k in kinds))
    print("OOV: the intended word is not in the dictionary; fixed: a space committed the intended "
          "word; top1/top3: it was first / in the first three of the strip; realw: the typo is "
          "itself a word (never corrected); clean ok: an error-free word stays as typed; "
          "broken: an error-free word got replaced")


if __name__ == "__main__":
    main()
