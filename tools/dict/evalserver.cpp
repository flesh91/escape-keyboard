// The keyboard's native dictionary engine behind a line protocol, for tools/dict/evaluate.py.
// Build: xcrun clang++ -O2 -w -isysroot "$(xcrun --show-sdk-path)" -I app/src/main/cpp \
//            tools/dict/evalserver.cpp app/src/main/cpp/dictionary.cpp \
//            app/src/main/cpp/char_utils.cpp -o /tmp/evalserver
// Run:   /tmp/evalserver main.dict [noedits | penalty=N]   (then one query per line on stdin)
//   noedits: without the missed / extra / swapped letter search (the engine before 1.1.1)
//   penalty=N: Dictionary::setEditPenalty(N)
//   V <TAB> word                      -> 1 or 0: Dictionary::isValidWord
//   F <TAB> word                      -> Dictionary::getWordFrequency (-1: not there)
//   B <TAB> prev <TAB> c,c,...        -> word/freq ... : getBigrams() with the alternatives of
//                                        the first typed letter, as BinaryDictionary asks
//   W <TAB> c,c,... <TAB> c,c,... ... -> word/freq ... : getSuggestions() with the alternatives
//                                        of every typed letter, then the one-wildcard retry
//                                        BinaryDictionary.getWords() makes below 5 results
// Codes are decimal UTF-16 code units, the typed (primary) one first. Every answer is one
// line, fields separated by tabs.
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include "dictionary.h"

using namespace latinime;

static const int MAX_WORD_LENGTH = 48, MAX_WORDS = 18, MAX_ALTERNATIVES = 16, MAX_BIGRAMS = 60;

static int fromUtf8(const char *s, const char *end, unsigned short *out, int max) {
    int n = 0;
    for (const unsigned char *p = (const unsigned char *) s;
            p < (const unsigned char *) end && *p && n < max - 1;) {
        unsigned c = *p++;
        if (c >= 0xE0) { c = ((c & 0x0F) << 12) | ((p[0] & 0x3F) << 6) | (p[1] & 0x3F); p += 2; }
        else if (c >= 0xC0) { c = ((c & 0x1F) << 6) | (p[0] & 0x3F); p += 1; }
        out[n++] = (unsigned short) c;
    }
    out[n] = 0;
    return n;
}

static void printUtf8(const unsigned short *w) {
    for (; *w; w++) {
        unsigned c = *w;
        if (c < 0x80) putchar(c);
        else if (c < 0x800) { putchar(0xC0 | (c >> 6)); putchar(0x80 | (c & 0x3F)); }
        else { putchar(0xE0 | (c >> 12)); putchar(0x80 | ((c >> 6) & 0x3F)); putchar(0x80 | (c & 0x3F)); }
    }
}

/** Parses "c,c,c" into out[0..MAX_ALTERNATIVES), the rest -1. */
static void parseCodes(const char *s, int *out) {
    for (int i = 0; i < MAX_ALTERNATIVES; i++) out[i] = -1;
    int i = 0;
    while (*s && *s != '\t' && *s != '\n' && i < MAX_ALTERNATIVES) {
        out[i++] = (int) strtol(s, (char **) &s, 10);
        if (*s == ',') s++;
    }
}

static void printWords(const unsigned short *words, const int *freqs, int count) {
    for (int j = 0; j < count; j++) {
        if (freqs[j] < 1) break;
        if (j) putchar('\t');
        printUtf8(&words[j * MAX_WORD_LENGTH]);
        printf("/%d", freqs[j]);
    }
    putchar('\n');
}

int main(int argc, char **argv) {
    if (argc < 2) { fprintf(stderr, "usage: %s main.dict [noedits|penalty=N]\n", argv[0]); return 2; }
    FILE *f = fopen(argv[1], "rb");
    if (!f) { perror(argv[1]); return 1; }
    fseek(f, 0, SEEK_END);
    long size = ftell(f);
    fseek(f, 0, SEEK_SET);
    unsigned char *data = (unsigned char *) malloc(size);
    if (fread(data, 1, size, f) != (size_t) size) return 1;
    fclose(f);
    Dictionary dict(data, 2, 2, (int) size);  // BinaryDictionary's multipliers
    for (int a = 2; a < argc; a++) {
        if (!strcmp(argv[a], "noedits")) dict.setStructuralEdits(false);
        else if (!strncmp(argv[a], "penalty=", 8)) dict.setEditPenalty(atoi(argv[a] + 8));
    }

    static char line[1 << 16];
    static unsigned short words[MAX_WORD_LENGTH * MAX_BIGRAMS];
    static int freqs[MAX_BIGRAMS];
    static int codes[MAX_WORD_LENGTH * MAX_ALTERNATIVES];
    while (fgets(line, sizeof line, stdin)) {
        char *nl = strchr(line, '\n');
        if (nl) *nl = 0;
        memset(words, 0, sizeof words);
        memset(freqs, 0, sizeof freqs);
        if (line[0] == 'V' && line[1] == '\t') {
            unsigned short w[MAX_WORD_LENGTH];
            int n = fromUtf8(line + 2, line + strlen(line), w, MAX_WORD_LENGTH);
            printf("%d\n", dict.isValidWord(w, n) ? 1 : 0);
        } else if (line[0] == 'F' && line[1] == '\t') {
            unsigned short w[MAX_WORD_LENGTH];
            int n = fromUtf8(line + 2, line + strlen(line), w, MAX_WORD_LENGTH);
            printf("%d\n", dict.getWordFrequency(w, n));
        } else if (line[0] == 'B' && line[1] == '\t') {
            char *tab = strchr(line + 2, '\t');
            if (!tab) { putchar('\n'); fflush(stdout); continue; }
            unsigned short prev[MAX_WORD_LENGTH];
            int pn = fromUtf8(line + 2, tab, prev, MAX_WORD_LENGTH);
            parseCodes(tab + 1, codes);
            dict.getBigrams(prev, pn, codes, 1, words, freqs,
                    MAX_WORD_LENGTH, MAX_BIGRAMS, MAX_ALTERNATIVES);
            printWords(words, freqs, MAX_BIGRAMS);
        } else if (line[0] == 'W' && line[1] == '\t') {
            for (int i = 0; i < MAX_WORD_LENGTH * MAX_ALTERNATIVES; i++) codes[i] = -1;
            int n = 0;
            for (char *p = line + 2; p && *p && n < MAX_WORD_LENGTH - 1; n++) {
                parseCodes(p, codes + n * MAX_ALTERNATIVES);
                p = strchr(p, '\t');
                if (p) p++;
            }
            int count = dict.getSuggestions(codes, n, words, freqs,
                    MAX_WORD_LENGTH, MAX_WORDS, MAX_ALTERNATIVES, -1, NULL, 0);
            if (count < 5) {
                for (int skip = 0; skip < n; skip++) {
                    int c = dict.getSuggestions(codes, n, words, freqs,
                            MAX_WORD_LENGTH, MAX_WORDS, MAX_ALTERNATIVES, skip, NULL, 0);
                    if (c > count) count = c;
                    if (c > 0) break;
                }
            }
            printWords(words, freqs, count);
        } else {
            putchar('\n');
        }
        fflush(stdout);
    }
    return 0;
}
