# Adds word pairs (bigrams) to a main dictionary: counts which word follows which in
# sentence files, keeps the pairs that tell the most about the next word, and writes them
# into the dictionary with makedict. With --add-words it also adds the words the corpora use
# often that the dictionary lacks (forms like вивчаєш are rare in wordfreq's sources).
#
# Context is what the keyboard sees: EditingUtil.getPreviousWord() gives the word before
# the one being typed only when nothing but spaces stands between them (a comma, full stop
# or bracket after it drops the context), and Suggest looks it up lowercased. So a pair is
# counted only for two neighbouring words with plain spaces between them.
#
# What a pair does in the keyboard (Suggest.addWord): a word in the previous word's list
# gets its score multiplied by 1.2 + 0.3 * f / 127, f being the pair's 7-bit frequency.
# Dictionary frequencies are linear in log frequency (build_dicts.py: 254 steps over about
# 5.5 zipf), so even x1.2 counts as a several times more frequent word: a pair is worth
# keeping only when the next word is clearly likelier after this word than in general.
#
# Usage:
#   python3 tools/dict/bigrams.py --lang uk --dict app/src/main/res/raw-uk/main.dict \
#       --corpus leipzig-uk-train.txt --corpus tatoeba-uk-train.txt --pairs 100000 \
#       --counts /tmp/uk-pairs.tsv --out /tmp/uk-main.dict
# --counts caches the counting (a TSV of prev, next, count, plus the word counts) so other
# --pairs values reuse it.
import argparse, math, os, re, sys
from collections import Counter

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import makedict
from wordrules import blocked, deletions

ALPHABETS = {
    "uk": set("абвгґдеєжзиіїйклмнопрстуфхцчшщьюя'-"),
    "ru": set("абвгдеёжзийклмнопрстуфхцчшщъыьэюя-"),
    "en": set("abcdefghijklmnopqrstuvwxyz'-"),
}
APOSTROPHES = str.maketrans({"’": "'", "ʼ": "'", "`": "'", "ʹ": "'"})
WORD = re.compile(r"[^\W\d_]+(?:['\-][^\W\d_]+)*")
EDGE = re.compile(r"^[\W\d_]+|[\W\d_]+$")
MAX_PER_WORD = makedict.MAX_BIGRAMS
# Suggest.BIGRAM_MULTIPLIER_MIN / _MAX: the multiplier f = 1 / f = 127 gives, minus 1
KB_MIN, KB_MAX = 0.2, 0.5


def pairs_in(line, alphabet):
    """(prev, word) for every word that has a previous word the keyboard would see."""
    tokens = line.translate(APOSTROPHES).split()
    prev = None
    for token in tokens:
        word = EDGE.sub("", token).lower()
        ok = bool(word) and WORD.fullmatch(word) is not None and set(word) <= alphabet
        if ok and prev is not None:
            yield prev, word
        # The next word keeps this one as context only if it is a bare word
        clean = token.lower()
        prev = clean if ok and clean == word else None


def count(paths, lang):
    alphabet = ALPHABETS[lang]
    pairs, words = Counter(), Counter()
    for path in paths:
        with open(path, encoding="utf-8") as f:
            for line in f:
                for prev, word in pairs_in(line, alphabet):
                    pairs[prev, word] += 1
                for token in line.translate(APOSTROPHES).split():
                    w = EDGE.sub("", token).lower()
                    if w and set(w) <= alphabet:
                        words[w] += 1
    return pairs, words


def prev_totals_of(pairs):
    """How many pairs every previous word starts: the denominator of P(next | prev)."""
    totals = Counter()
    for (p, _), c in pairs.items():
        totals[p] += c
    return totals


def save_counts(path, pairs, words):
    """The cache keeps the totals of every previous word, then only the pairs seen twice or
    more (single ones are noise and most of the file): select() gets the same lifts either
    way."""
    with open(path, "w", encoding="utf-8") as f:
        for w, c in words.items():
            f.write(f"W\t{w}\t{c}\n")
        for p, c in prev_totals_of(pairs).items():
            f.write(f"T\t{p}\t{c}\n")
        for (p, w), c in pairs.items():
            if c >= 2:
                f.write(f"P\t{p}\t{w}\t{c}\n")


def load_counts(path):
    """(pairs, words, prev totals) from save_counts(); totals None in an old cache."""
    pairs, words, totals = Counter(), Counter(), Counter()
    with open(path, encoding="utf-8") as f:
        for line in f:
            parts = line.rstrip("\n").split("\t")
            if parts[0] == "W":
                words[parts[1]] = int(parts[2])
            elif parts[0] == "T":
                totals[parts[1]] = int(parts[2])
            else:
                pairs[parts[1], parts[2]] = int(parts[3])
    return pairs, words, totals or None


# Letters only one of the two Cyrillic languages has (build_dicts.OWN)
OWN = {"uk": set("ґєії'"), "ru": set("ёъыэ"), "en": set()}


def corpus_words(words, dictionary, lang, min_count=5, max_freq=40, other_dictionary=()):
    """[(word, freq)] for the words seen at least min_count times that the dictionary lacks.

    Their frequency grows with the count (count min_count: 1, ten times more: +10) up to
    max_freq, below the common words. A word one letter away from a far more frequent one
    and seldom seen is taken for its typo and left out (so it still gets corrected); a swear
    word, and in uk/ru a word the other language's dictionary has without a letter of this
    language, are kept valid but never suggested (frequency 0), as build_dicts.py does."""
    alphabet = ALPHABETS[lang]
    freq = {}
    for w, f in dictionary:
        freq[w.lower()] = max(f, freq.get(w.lower(), 0))
    frequent = {w for w, f in freq.items() if f >= 60}
    near = {}  # a frequent word with one letter dropped -> the word
    for w in sorted(frequent, key=lambda w: (-freq[w], w)):  # the most frequent rival first
        for d in sorted(deletions(w)):
            near.setdefault(d, w)
    other = {w.lower() for w, _ in other_dictionary}
    out = []
    for w, c in words.items():
        if c < min_count or w in freq or len(w) < 2 or not set(w) <= alphabet:
            continue
        if not w[0].isalpha() or not w[-1].isalpha() or re.search(r"(.)\1\1", w):
            continue
        f = max(1, min(max_freq, 1 + round(10 * math.log10(c / min_count))))
        if c < 20:
            dels = sorted(deletions(w))
            rival = (next((d for d in dels if d in frequent), None) or near.get(w)
                     or next((near[d] for d in dels if d in near), None))
            if rival and freq[rival] - f >= 90:
                continue
        if blocked(lang, w) or (w in other and not set(w) & OWN[lang]):
            f = 0
        out.append((w, f))
    return out


def select(pairs, words, dictionary, budget, min_count=3, min_boost=0.08, kb=(KB_MIN, KB_MAX),
           prev_totals=None):
    """{prev: [(next, f 1..127)]}, at most `budget` pairs in all.

    The multiplier a pair deserves: its log lift (how many times likelier the next word is
    after prev than anywhere) expressed in dictionary frequency steps, relative to the next
    word's own frequency: boost = 45.6 * log10(lift) / freq(next), the multiplier being
    1 + boost. Pairs below min_boost are not worth a place; the boost maps onto the keyboard's
    1.2..1.5 range (lower ones get 1.2, higher ones 1.5). The budget goes to the pairs seen
    most often."""
    freq = dict(dictionary)
    # Corpus words are lower case; the dictionary has some capitalised (I, I'm, Monday): a pair
    # goes to the dictionary's spelling, as the keyboard sees the previous word once committed
    spelling = {}
    for w in freq:
        if w.lower() not in spelling or w == w.lower():
            spelling[w.lower()] = w
    total = sum(words.values())
    if prev_totals is None:
        prev_totals = prev_totals_of(pairs)
    candidates = []
    for (p, w), c in pairs.items():
        if c < min_count or words[w] == 0:
            continue
        lw, lp = w, p
        p, w = spelling.get(p), spelling.get(w)
        if p is None or w is None or freq[w] < 1:
            continue
        lift = (c / prev_totals[lp]) / (words[lw] / total)
        if lift <= 1:
            continue
        boost = 45.6 * math.log10(lift) / freq[w]
        if boost < min_boost:
            continue
        candidates.append((c, p, w, boost))
    candidates.sort(key=lambda x: (-x[0], x[1], x[2]))
    out, kept = {}, 0
    for c, p, w, boost in candidates:
        if kept >= budget:
            break
        lst = out.setdefault(p, [])
        if len(lst) >= MAX_PER_WORD:
            continue
        m = min(max(boost, kb[0]), kb[1])
        f = max(1, min(127, round((m - kb[0]) / (kb[1] - kb[0]) * 127)))
        lst.append((w, f, c))
        kept += 1
    # The keyboard reads a word's list in order and stops at 60: most frequent pairs first
    return {p: [(w, f) for w, f, _ in sorted(lst, key=lambda x: -x[2])] for p, lst in out.items()}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--lang", required=True, choices=sorted(ALPHABETS))
    ap.add_argument("--dict", required=True, help="the main.dict to add pairs to")
    ap.add_argument("--corpus", action="append", default=[], help="sentences, one per line")
    ap.add_argument("--counts", help="cache file for the counts")
    ap.add_argument("--pairs", type=int, default=100000, help="how many pairs at most")
    ap.add_argument("--min-count", type=int, default=3)
    ap.add_argument("--min-boost", type=float, default=0.08)
    ap.add_argument("--add-words", action="store_true",
                    help="also add the frequent corpus words the dictionary lacks")
    ap.add_argument("--min-word-count", type=int, default=5)
    ap.add_argument("--other-dict", help="the other Cyrillic language's main.dict (uk/ru)")
    ap.add_argument("--multiplier", default="1.2,1.5",
                    help="Suggest.BIGRAM_MULTIPLIER_MIN,_MAX the pairs are written for")
    ap.add_argument("--out", required=True)
    args = ap.parse_args()

    totals = None
    if args.counts and os.path.exists(args.counts):
        pairs, words, totals = load_counts(args.counts)
        if totals is None:
            sys.exit(f"{args.counts} has no per-word totals (an older cache): count again")
    else:
        pairs, words = count(args.corpus, args.lang)
        totals = prev_totals_of(pairs)
        if args.counts:
            save_counts(args.counts, pairs, words)
    dictionary = makedict.read(args.dict)
    added = []
    if args.add_words:
        other = makedict.read(args.other_dict) if args.other_dict else ()
        added = corpus_words(words, dictionary, args.lang, args.min_word_count, other_dictionary=other)
        dictionary = dictionary + added
    base = len(makedict.encode(dictionary))
    # Every pair takes 4 bytes (a word's first one 3, its 0 byte goes): fit the 4 MB limit
    room = (makedict.MAX_ADDRESS - base) // 4 - 1000
    lo, hi = (float(x) - 1 for x in args.multiplier.split(","))
    bigrams = select(pairs, words, dictionary, min(args.pairs, max(room, 0)), args.min_count,
                     args.min_boost, (lo, hi), totals)
    n = sum(len(v) for v in bigrams.values())
    size = makedict.write(args.out, dictionary, bigrams)
    print(f"{args.out}: {len(added)} words added ({sum(f == 0 for _, f in added)} unsuggested), "
          f"{n} pairs for {len(bigrams)} words, {size} bytes ({size - base} for the pairs)")


if __name__ == "__main__":
    main()
