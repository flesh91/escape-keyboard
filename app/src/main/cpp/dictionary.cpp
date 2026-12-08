/*
**
** Copyright 2009, The Android Open Source Project
** Modifications Copyright (C) 2026 Yaroslav Bezzubets
**
** Licensed under the Apache License, Version 2.0 (the "License");
** you may not use this file except in compliance with the License.
** You may obtain a copy of the License at
**
**     http://www.apache.org/licenses/LICENSE-2.0
**
** Unless required by applicable law or agreed to in writing, software
** distributed under the License is distributed on an "AS IS" BASIS,
** WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
** See the License for the specific language governing permissions and
** limitations under the License.
*/

#include <stdio.h>
#include <fcntl.h>
#include <sys/mman.h>
#include <string.h>
//#define LOG_TAG "dictionary.cpp"
//#include <cutils/log.h>
#define LOGI

#include "dictionary.h"
#include "basechars.h"
#include "char_utils.h"

#define DEBUG_DICT 0
#define DICTIONARY_VERSION_MIN 200
#define DICTIONARY_HEADER_SIZE 2
#define NOT_VALID_WORD -99

namespace latinime {

Dictionary::Dictionary(void *dict, int typedLetterMultiplier, int fullWordMultiplier, int size)
{
    mDict = (unsigned char*) dict;
    mTypedLetterMultiplier = typedLetterMultiplier;
    mFullWordMultiplier = fullWordMultiplier;
    mDictSize = size;
    mStructuralEdits = true;
    mEditPenalty = 2;
    getVersionNumber();
}

Dictionary::~Dictionary()
{
}

int Dictionary::getSuggestions(int *codes, int codesSize, unsigned short *outWords, int *frequencies,
        int maxWordLength, int maxWords, int maxAlternatives, int skipPos,
        int *nextLetters, int nextLettersSize)
{
    int suggWords;
    mFrequencies = frequencies;
    mOutputChars = outWords;
    mInputCodes = codes;
    mInputLength = codesSize;
    mMaxAlternatives = maxAlternatives;
    mMaxWordLength = maxWordLength;
    mMaxWords = maxWords;
    mSkipPos = skipPos;
    mMaxEditDistance = mInputLength < 5 ? 2 : mInputLength / 2;
    mNextLettersFrequencies = nextLetters;
    mNextLettersSize = nextLettersSize;

    if (checkIfDictVersionIsLatest()) {
        getWordsRec(DICTIONARY_HEADER_SIZE, 0, mInputLength * 3, false, 1, 0, 0, 0);
    } else {
        getWordsRec(0, 0, mInputLength * 3, false, 1, 0, 0, 0);
    }

    // Get the word count
    suggWords = 0;
    while (suggWords < mMaxWords && mFrequencies[suggWords] > 0) suggWords++;
    if (DEBUG_DICT) LOGI("Returning %d words", suggWords);

    if (DEBUG_DICT) {
        LOGI("Next letters: ");
        for (int k = 0; k < nextLettersSize; k++) {
            if (mNextLettersFrequencies[k] > 0) {
                LOGI("%c = %d,", k, mNextLettersFrequencies[k]);
            }
        }
        LOGI("\n");
    }
    return suggWords;
}

void
Dictionary::registerNextLetter(unsigned short c)
{
    if (c < mNextLettersSize) {
        mNextLettersFrequencies[c]++;
    }
}

void
Dictionary::getVersionNumber()
{
    mVersion = (mDict[0] & 0xFF);
    mBigram = (mDict[1] & 0xFF);
    LOGI("IN NATIVE SUGGEST Version: %d Bigram : %d \n", mVersion, mBigram);
}

// Checks whether it has the latest dictionary or the old dictionary
bool
Dictionary::checkIfDictVersionIsLatest()
{
    return (mVersion >= DICTIONARY_VERSION_MIN) && (mBigram == 1 || mBigram == 0);
}

unsigned short
Dictionary::getChar(int *pos)
{
    if (*pos < 0 || *pos >= mDictSize) return 0;
    unsigned short ch = (unsigned short) (mDict[(*pos)++] & 0xFF);
    // If the code is 255, then actual 16 bit code follows (in big endian)
    if (ch == 0xFF) {
        ch = ((mDict[*pos] & 0xFF) << 8) | (mDict[*pos + 1] & 0xFF);
        (*pos) += 2;
    }
    return ch;
}

int
Dictionary::getAddress(int *pos)
{
    if (*pos < 0 || *pos >= mDictSize) return 0;
    int address = 0;
    if ((mDict[*pos] & FLAG_ADDRESS_MASK) == 0) {
        *pos += 1;
    } else {
        address += (mDict[*pos] & (ADDRESS_MASK >> 16)) << 16;
        address += (mDict[*pos + 1] & 0xFF) << 8;
        address += (mDict[*pos + 2] & 0xFF);
        *pos += 3;
    }
    if (address < 0 || address >= mDictSize) return 0;
    return address;
}

int
Dictionary::getFreq(int *pos)
{
    if (*pos < 0 || *pos >= mDictSize) return 0;
    int freq = mDict[(*pos)++] & 0xFF;

    if (checkIfDictVersionIsLatest()) {
        // skipping bigram
        int bigramExist = (mDict[*pos] & FLAG_BIGRAM_READ);
        if (bigramExist > 0) {
            int nextBigramExist = 1;
            while (nextBigramExist > 0) {
                (*pos) += 3;
                nextBigramExist = (mDict[(*pos)++] & FLAG_BIGRAM_CONTINUED);
            }
        } else {
            (*pos)++;
        }
    }

    return freq;
}

int
Dictionary::wideStrLen(unsigned short *str)
{
    if (!str) return 0;
    unsigned short *end = str;
    while (*end)
        end++;
    return end - str;
}

bool
Dictionary::addWord(unsigned short *word, int length, int frequency)
{
    word[length] = 0;
    if (DEBUG_DICT) {
        char s[length + 1];
        for (int i = 0; i <= length; i++) s[i] = word[i];
        LOGI("Found word = %s, freq = %d : \n", s, frequency);
    }

    // The same word found again (along another path, with an edit, in a later skip pass):
    // only its best score counts
    for (int i = 0; i < mMaxWords && mFrequencies[i] > 0; i++) {
        unsigned short *w = mOutputChars + i * mMaxWordLength;
        if (wideStrLen(w) != length || memcmp(w, word, length * sizeof(short)) != 0) continue;
        if (mFrequencies[i] >= frequency) return false;
        memmove(mFrequencies + i, mFrequencies + i + 1, (mMaxWords - i - 1) * sizeof(int));
        mFrequencies[mMaxWords - 1] = 0;
        memmove(w, w + mMaxWordLength, (mMaxWords - i - 1) * mMaxWordLength * sizeof(short));
        memset(mOutputChars + (mMaxWords - 1) * mMaxWordLength, 0, mMaxWordLength * sizeof(short));
        break;
    }

    // Find the right insertion point
    int insertAt = 0;
    while (insertAt < mMaxWords) {
        if (frequency > mFrequencies[insertAt]
                 || (mFrequencies[insertAt] == frequency
                     && length < wideStrLen(mOutputChars + insertAt * mMaxWordLength))) {
            break;
        }
        insertAt++;
    }
    if (insertAt < mMaxWords) {
        memmove((char*) mFrequencies + (insertAt + 1) * sizeof(mFrequencies[0]),
               (char*) mFrequencies + insertAt * sizeof(mFrequencies[0]),
               (mMaxWords - insertAt - 1) * sizeof(mFrequencies[0]));
        mFrequencies[insertAt] = frequency;
        memmove((char*) mOutputChars + (insertAt + 1) * mMaxWordLength * sizeof(short),
               (char*) mOutputChars + (insertAt    ) * mMaxWordLength * sizeof(short),
               (mMaxWords - insertAt - 1) * sizeof(short) * mMaxWordLength);
        unsigned short *dest = mOutputChars + (insertAt    ) * mMaxWordLength;
        while (length--) {
            *dest++ = *word++;
        }
        *dest = 0; // NULL terminate
        if (DEBUG_DICT) LOGI("Added word at %d\n", insertAt);
        return true;
    }
    return false;
}

bool
Dictionary::addWordBigram(unsigned short *word, int length, int frequency)
{
    word[length] = 0;
    if (DEBUG_DICT) {
        char s[length + 1];
        for (int i = 0; i <= length; i++) s[i] = word[i];
        LOGI("Bigram: Found word = %s, freq = %d : \n", s, frequency);
    }

    // Find the right insertion point
    int insertAt = 0;
    while (insertAt < mMaxBigrams) {
        if (frequency > mBigramFreq[insertAt]
                 || (mBigramFreq[insertAt] == frequency
                     && length < wideStrLen(mBigramChars + insertAt * mMaxWordLength))) {
            break;
        }
        insertAt++;
    }
    LOGI("Bigram: InsertAt -> %d maxBigrams: %d\n", insertAt, mMaxBigrams);
    if (insertAt < mMaxBigrams) {
        memmove((char*) mBigramFreq + (insertAt + 1) * sizeof(mBigramFreq[0]),
               (char*) mBigramFreq + insertAt * sizeof(mBigramFreq[0]),
               (mMaxBigrams - insertAt - 1) * sizeof(mBigramFreq[0]));
        mBigramFreq[insertAt] = frequency;
        memmove((char*) mBigramChars + (insertAt + 1) * mMaxWordLength * sizeof(short),
               (char*) mBigramChars + (insertAt    ) * mMaxWordLength * sizeof(short),
               (mMaxBigrams - insertAt - 1) * sizeof(short) * mMaxWordLength);
        unsigned short *dest = mBigramChars + (insertAt    ) * mMaxWordLength;
        while (length--) {
            *dest++ = *word++;
        }
        *dest = 0; // NULL terminate
        if (DEBUG_DICT) LOGI("Bigram: Added word at %d\n", insertAt);
        return true;
    }
    return false;
}

unsigned short
Dictionary::toLowerCase(unsigned short c) {
    if (c < sizeof(BASE_CHARS) / sizeof(BASE_CHARS[0])) {
        c = BASE_CHARS[c];
    }
    if (c >='A' && c <= 'Z') {
        c |= 32;
    } else if (c > 127) {
        c = latin_tolower(c);
    }
    return c;
}

bool
Dictionary::sameAsTyped(unsigned short *word, int length)
{
    if (length != mInputLength) {
        return false;
    }
    int *inputCodes = mInputCodes;
    while (length--) {
        if ((unsigned int) *inputCodes != (unsigned int) *word) {
            return false;
        }
        inputCodes += mMaxAlternatives;
        word++;
    }
    return true;
}

static char QUOTE = '\'';
// A hyphen the user did not type is skipped like the apostrophe: "щонебудь" finds "що-небудь"
static char HYPHEN = '-';

void
Dictionary::addCandidate(int length, int frequency, int edits)
{
    if (edits > 0) {
        // Swapping two equal letters gives back the typed word itself
        if (sameAsTyped(mWord, length)) return;
        frequency /= mEditPenalty;
    }
    if (frequency > 0) addWord(mWord, length, frequency);
}

// Besides typing a neighbouring key (the codes' alternatives), the search allows one
// structural edit per word (edits counts them): a letter the user missed, an extra letter
// (a doubled one too) or two neighbouring letters swapped.
void
Dictionary::getWordsRec(int pos, int depth, int maxDepth, bool completion, int snr, int inputIndex,
                        int diffs, int edits)
{
    // Optimization: Prune out words that are too long compared to how much was typed.
    if (depth > maxDepth) {
        return;
    }
    if (diffs > mMaxEditDistance) {
        return;
    }
    const int groupPos = pos;
    int count = getCount(&pos);
    int *currentChars = NULL;
    if (mInputLength <= inputIndex) {
        completion = true;
    } else {
        currentChars = mInputCodes + (inputIndex * mMaxAlternatives);
    }
    const bool canEdit = mStructuralEdits && !completion && edits == 0 && mSkipPos < 0;

    // An extra typed letter: this same group, matched against the next typed letter (an
    // extra last letter is taken at the word's own node, below)
    if (canEdit && inputIndex + 1 < mInputLength) {
        getWordsRec(groupPos, depth, maxDepth, false, snr, inputIndex + 1, diffs, 1);
    }

    for (int i = 0; i < count; i++) {
        // -- at char
        unsigned short c = getChar(&pos);
        // -- at flag/add
        unsigned short lowerC = toLowerCase(c);
        bool terminal = getTerminal(&pos);
        int childrenAddress = getAddress(&pos);
        // -- after address or flag
        int freq = 1;
        if (terminal) freq = getFreq(&pos);
        // -- after add or freq

        // If we are only doing completions, no need to look at the typed characters.
        if (completion) {
            mWord[depth] = c;
            if (terminal) {
                addCandidate(depth + 1, freq * snr, edits);
                if (depth >= mInputLength && mSkipPos < 0 && edits == 0) {
                    registerNextLetter(mWord[mInputLength]);
                }
            }
            if (childrenAddress != 0) {
                getWordsRec(childrenAddress, depth + 1, maxDepth,
                            completion, snr, inputIndex, diffs, edits);
            }
        } else if ((c == QUOTE && currentChars[0] != QUOTE)
                || (c == HYPHEN && currentChars[0] != HYPHEN) || mSkipPos == depth) {
            // Skip the ' or - or other letter and continue deeper
            mWord[depth] = c;
            if (childrenAddress != 0) {
                getWordsRec(childrenAddress, depth + 1, maxDepth, false, snr, inputIndex, diffs,
                            edits);
            }
        } else {
            int j = 0;
            while (currentChars[j] > 0) {
                if (currentChars[j] == lowerC || currentChars[j] == c) {
                    int addedWeight = j == 0 ? mTypedLetterMultiplier : 1;
                    mWord[depth] = c;
                    if (mInputLength == inputIndex + 1) {
                        if (terminal) {
                            if (//INCLUDE_TYPED_WORD_IF_VALID ||
                                !sameAsTyped(mWord, depth + 1)) {
                                int finalFreq = freq * snr * addedWeight;
                                if (mSkipPos < 0) finalFreq *= mFullWordMultiplier;
                                addCandidate(depth + 1, finalFreq, edits);
                            }
                        }
                        if (childrenAddress != 0) {
                            getWordsRec(childrenAddress, depth + 1,
                                    maxDepth, true, snr * addedWeight, inputIndex + 1,
                                    diffs + (j > 0), edits);
                        }
                    } else {
                        // One typed letter left over after a whole word: an extra last letter
                        if (terminal && canEdit && inputIndex + 2 == mInputLength) {
                            addCandidate(depth + 1,
                                    freq * snr * addedWeight * mFullWordMultiplier, 1);
                        }
                        if (childrenAddress != 0) {
                            getWordsRec(childrenAddress, depth + 1, maxDepth,
                                    false, snr * addedWeight, inputIndex + 1, diffs + (j > 0),
                                    edits);
                        }
                    }
                }
                j++;
                if (mSkipPos >= 0) break;
            }
            if (canEdit && childrenAddress != 0) {
                // A missed letter: c was never typed, the same typed letter goes on below it
                mWord[depth] = c;
                getWordsRec(childrenAddress, depth + 1, maxDepth, false, snr, inputIndex, diffs,
                            1);
                // Two letters swapped: c is the next typed letter, this one comes right below
                if (inputIndex + 1 < mInputLength) {
                    int next = mInputCodes[(inputIndex + 1) * mMaxAlternatives];
                    if (next != currentChars[0] && (next == lowerC || next == c)) {
                        mWord[depth] = c;
                        getTransposedRec(childrenAddress, depth + 1, maxDepth,
                                         snr * mTypedLetterMultiplier, inputIndex, diffs);
                    }
                }
            }
        }
    }
}

// The second half of two swapped letters: mWord[depth - 1] holds the letter typed at
// inputIndex + 1, and this group must have the one typed at inputIndex.
void
Dictionary::getTransposedRec(int pos, int depth, int maxDepth, int snr, int inputIndex, int diffs)
{
    const int typed = mInputCodes[inputIndex * mMaxAlternatives];
    int count = getCount(&pos);
    for (int i = 0; i < count; i++) {
        unsigned short c = getChar(&pos);
        unsigned short lowerC = toLowerCase(c);
        bool terminal = getTerminal(&pos);
        int childrenAddress = getAddress(&pos);
        int freq = 1;
        if (terminal) freq = getFreq(&pos);
        if (typed != lowerC && typed != c) continue;
        mWord[depth] = c;
        const int weight = snr * mTypedLetterMultiplier;
        if (inputIndex + 2 == mInputLength) {
            if (terminal) addCandidate(depth + 1, freq * weight * mFullWordMultiplier, 1);
            if (childrenAddress != 0) {
                getWordsRec(childrenAddress, depth + 1, maxDepth, true, weight, inputIndex + 2,
                            diffs, 1);
            }
        } else if (childrenAddress != 0) {
            getWordsRec(childrenAddress, depth + 1, maxDepth, false, weight, inputIndex + 2,
                        diffs, 1);
        }
    }
}

int
Dictionary::getBigramAddress(int *pos, bool advance)
{
    if (*pos < 0 || *pos >= mDictSize) return 0;
    int address = 0;

    address += (mDict[*pos] & 0x3F) << 16;
    address += (mDict[*pos + 1] & 0xFF) << 8;
    address += (mDict[*pos + 2] & 0xFF);

    if (advance) {
        *pos += 3;
    }

    if (address < 0 || address >= mDictSize) return 0;
    return address;
}

int
Dictionary::getBigramFreq(int *pos)
{
    if (*pos < 0 || *pos >= mDictSize) return 0;
    int freq = mDict[(*pos)++] & FLAG_BIGRAM_FREQ;

    return freq;
}


int
Dictionary::getBigrams(unsigned short *prevWord, int prevWordLength, int *codes, int codesSize,
        unsigned short *bigramChars, int *bigramFreq, int maxWordLength, int maxBigrams,
        int maxAlternatives)
{
    mBigramFreq = bigramFreq;
    mBigramChars = bigramChars;
    mInputCodes = codes;
    mInputLength = codesSize;
    mMaxWordLength = maxWordLength;
    mMaxBigrams = maxBigrams;
    mMaxAlternatives = maxAlternatives;

    if (mBigram == 1 && checkIfDictVersionIsLatest()) {
        int pos = isValidWordRec(DICTIONARY_HEADER_SIZE, prevWord, 0, prevWordLength);
        LOGI("Pos -> %d\n", pos);
        if (pos < 0) {
            return 0;
        }

        int bigramCount = 0;
        int bigramExist = (mDict[pos] & FLAG_BIGRAM_READ);
        if (bigramExist > 0) {
            int nextBigramExist = 1;
            while (nextBigramExist > 0 && bigramCount < maxBigrams) {
                int bigramAddress = getBigramAddress(&pos, true);
                int frequency = (FLAG_BIGRAM_FREQ & mDict[pos]);
                // search for all bigrams and store them
                searchForTerminalNode(bigramAddress, frequency);
                nextBigramExist = (mDict[pos++] & FLAG_BIGRAM_CONTINUED);
                bigramCount++;
            }
        }

        return bigramCount;
    }
    return 0;
}

void
Dictionary::searchForTerminalNode(int addressLookingFor, int frequency)
{
    // Rebuilds the word whose node starts at addressLookingFor (the address a bigram
    // entry stores). The writer lays groups out depth first, so each child's subtree
    // starts at its children address and runs up to the next child's: at every level the
    // target is either a node of this group or under the child with the highest children
    // address not past it. Characters are read with getChar(), so 16-bit characters
    // (0xFF + two bytes, every Cyrillic letter) work too.
    unsigned short word[mMaxWordLength + 1];
    int group = DICTIONARY_HEADER_SIZE;
    int depth = 0;

    while (depth < mMaxWordLength) {
        int pos = group;
        int count = getCount(&pos);
        int nextGroup = 0;
        unsigned short nextChar = 0;
        for (int i = 0; i < count; i++) {
            int nodeStart = pos;
            unsigned short c = getChar(&pos);
            bool terminal = getTerminal(&pos);
            int childrenAddress = getAddress(&pos);
            if (terminal) {
                if (nodeStart == addressLookingFor) {
                    word[depth] = c;
                    if (checkFirstCharacter(word)) {
                        addWordBigram(word, depth + 1, frequency);
                    }
                    return;
                }
                getFreq(&pos);  // also skips the node's bigram list
            }
            if (childrenAddress != 0 && childrenAddress <= addressLookingFor
                    && childrenAddress > nextGroup) {
                nextGroup = childrenAddress;
                nextChar = c;
            }
        }
        if (nextGroup <= group) {
            LOGI("ERROR!!! Cannot find bigram!!");
            return;
        }
        word[depth++] = nextChar;
        group = nextGroup;
    }
}

bool
Dictionary::checkFirstCharacter(unsigned short *word)
{
    // Checks whether this word starts with same character or neighboring characters of
    // what user typed.

    int *inputCodes = mInputCodes;
    int maxAlt = mMaxAlternatives;
    while (maxAlt > 0) {
        if ((unsigned int) *inputCodes == (unsigned int) *word) {
            return true;
        }
        inputCodes++;
        maxAlt--;
    }
    return false;
}

int
Dictionary::getWordFrequency(unsigned short *word, int length)
{
    if (length <= 0) return -1;
    int pos = isValidWordRec(checkIfDictVersionIsLatest() ? DICTIONARY_HEADER_SIZE : 0,
            word, 0, length);
    if (pos == NOT_VALID_WORD) return -1;
    // isValidWordRec() gives the position right after the frequency byte
    return mDict[pos - 1] & 0xFF;
}

bool
Dictionary::isValidWord(unsigned short *word, int length)
{
    if (checkIfDictVersionIsLatest()) {
        return (isValidWordRec(DICTIONARY_HEADER_SIZE, word, 0, length) != NOT_VALID_WORD);
    } else {
        return (isValidWordRec(0, word, 0, length) != NOT_VALID_WORD);
    }
}

int
Dictionary::isValidWordRec(int pos, unsigned short *word, int offset, int length) {
    // returns address of bigram data of that word
    // return -99 if not found

    int count = getCount(&pos);
    unsigned short currentChar = (unsigned short) word[offset];
    for (int j = 0; j < count; j++) {
        unsigned short c = getChar(&pos);
        int terminal = getTerminal(&pos);
        int childPos = getAddress(&pos);
        if (c == currentChar) {
            if (offset == length - 1) {
                if (terminal) {
                    return (pos+1);
                }
            } else {
                if (childPos != 0) {
                    int t = isValidWordRec(childPos, word, offset + 1, length);
                    if (t > 0) {
                        return t;
                    }
                }
            }
        }
        if (terminal) {
            getFreq(&pos);
        }
        // There could be two instances of each alphabet - upper and lower case. So continue
        // looking ...
    }
    return NOT_VALID_WORD;
}


} // namespace latinime
