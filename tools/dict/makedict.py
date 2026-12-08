# Writes a main dictionary in the binary format read by app/src/main/cpp/dictionary.cpp
# (the Gingerbread LatinIME trie, version >= 200).
#
# Layout: 2-byte header [version, has-bigrams], then node groups:
#   group = count (1 byte, <= 255) + count children
#   child = char (1 byte, or 0xFF + 16-bit big endian for chars >= 0xFF)
#           + flags/address: 0x80 terminal, 0x40 has children; with children 3 bytes,
#             the low 6 bits of the first byte and the next two bytes are the absolute
#             offset of the children group (22 bits), without children 1 byte
#           + for a terminal: frequency (1 byte), then its bigrams: a single 0 byte for none,
#             else 4 bytes per next word: 0x80 | the 22-bit address of the next word's node
#             (where its char starts) in 3 bytes, then 0x80 if another entry follows | the
#             bigram frequency (1..127)
# Groups are laid out depth first: the engine finds the word a bigram points to by going
# down to the child whose children address is the highest one not past the target, which
# only works when every subtree is contiguous and starts at its children address.
# A word with frequency 0 is valid (so never autocorrected) but never suggested: the engine
# only keeps suggestions with a frequency above 0.
# Usage (module): write(path, [(word, freq 0..255), ...], {word: [(next, freq 1..127), ...]})
# The engine reads at most 60 bigrams of a word (Suggest.PREF_MAX_BIGRAMS), in file order:
# give them most frequent first.
import struct
from collections import deque

VERSION = 200
MAX_ADDRESS = 0x3FFFFF


class Node:
    __slots__ = ("children", "freq")

    def __init__(self):
        self.children = {}
        self.freq = None  # None: not the end of a word


def _char_size(c):
    return 1 if ord(c) < 0xFF else 3


def build_trie(words):
    root = Node()
    for word, freq in words:
        node = root
        for c in word:
            node = node.children.setdefault(c, Node())
        node.freq = freq if node.freq is None else max(node.freq, freq)
    return root


MAX_BIGRAMS = 60


def _group_size(node, bigrams):
    size = 1
    for c, child in node.children.items():
        size += _char_size(c) + (3 if child.children else 1)
        if child.freq is not None:
            size += 1 + max(1, 4 * len(bigrams.get(id(child), ())))
    return size


def encode(words, bigrams=None):
    """bytes of the dictionary for (word, freq 0..255) pairs and {word: [(next, freq)]}."""
    root = build_trie(words)
    # Children ordered by their best word, so the common words come first in each group
    best = {}

    def rank(node):
        b = node.freq or 0
        for child in node.children.values():
            b = max(b, rank(child))
        best[id(node)] = b
        return b

    rank(root)

    def ordered(node):
        return sorted(node.children.items(), key=lambda kv: -best[id(kv[1])])

    def find(word):
        node = root
        for c in word:
            node = node.children.get(c)
            if node is None:
                return None
        return node if node.freq is not None else None

    # Bigram lists by node, only for pairs whose both words are in the dictionary
    lists = {}
    for prev, nexts in (bigrams or {}).items():
        node = find(prev)
        if node is None:
            continue
        kept = []
        for nxt, freq in nexts:
            target = find(nxt)
            if target is not None and 1 <= freq <= 127:
                kept.append((target, freq))
            if len(kept) == MAX_BIGRAMS:
                break
        if kept:
            lists[id(node)] = kept

    order, offsets = [], {}
    pos = 2

    def place(node):  # depth first: a group, then each child's subtree in group order
        nonlocal pos
        if len(node.children) > 255:
            raise ValueError("more than 255 children in one node")
        offsets[id(node)] = pos
        pos += _group_size(node, lists)
        order.append(node)
        for _, child in ordered(node):
            if child.children:
                place(child)

    place(root)
    if pos > MAX_ADDRESS:
        raise ValueError(f"dictionary of {pos} bytes exceeds the 22-bit address space")

    # Where each node starts (its char), for the bigram targets
    starts = {}
    for node in order:
        p = offsets[id(node)] + 1
        for c, child in ordered(node):
            starts[id(child)] = p
            p += _char_size(c) + (3 if child.children else 1)
            if child.freq is not None:
                p += 1 + max(1, 4 * len(lists.get(id(child), ())))

    out = bytearray([VERSION, 1 if lists else 0])
    for node in order:
        assert len(out) == offsets[id(node)]
        out.append(len(node.children))
        for c, child in ordered(node):
            assert len(out) == starts[id(child)]
            code = ord(c)
            if code < 0xFF:
                out.append(code)
            else:
                out += struct.pack(">BH", 0xFF, code)
            flags = 0 if child.freq is None else 0x80
            if child.children:
                addr = offsets[id(child)]
                out += bytes([flags | 0x40 | (addr >> 16), (addr >> 8) & 0xFF, addr & 0xFF])
            else:
                out.append(flags)
            if child.freq is not None:
                out.append(child.freq)
                entries = lists.get(id(child), ())
                if not entries:
                    out.append(0)
                for i, (target, freq) in enumerate(entries):
                    addr = starts[id(target)]
                    more = 0x80 if i < len(entries) - 1 else 0
                    out += bytes([0x80 | (addr >> 16), (addr >> 8) & 0xFF, addr & 0xFF,
                                  more | freq])
    return bytes(out)


def write(path, words, bigrams=None):
    data = encode(words, bigrams)
    with open(path, "wb") as f:
        f.write(data)
    return len(data)


def read(path):
    """[(word, freq)] of a dictionary file this module wrote (its bigrams are skipped)."""
    d = open(path, "rb").read()
    out = []

    def char(p):
        if d[p] == 0xFF:
            return (d[p + 1] << 8) | d[p + 2], p + 3
        return d[p], p + 1

    stack = [(2, "")]
    while stack:
        pos, prefix = stack.pop()
        count = d[pos]
        pos += 1
        for _ in range(count):
            c, pos = char(pos)
            flags = d[pos]
            if flags & 0x40:
                addr = ((flags & 0x3F) << 16) | (d[pos + 1] << 8) | d[pos + 2]
                pos += 3
            else:
                addr = 0
                pos += 1
            word = prefix + chr(c)
            if flags & 0x80:
                out.append((word, d[pos]))
                pos += 1
                if d[pos] & 0x80:
                    while True:
                        more = d[pos + 3] & 0x80
                        pos += 4
                        if not more:
                            break
                else:
                    pos += 1
            if addr:
                stack.append((addr, word))
    return out
