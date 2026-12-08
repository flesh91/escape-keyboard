# Word rules shared by build_dicts.py (needs wordfreq) and bigrams.py (corpus words): which
# words are kept valid but never suggested, and what counts as one typo away.
import re

# Words kept valid (never autocorrected away) but never suggested
# Stems that are safe to look for anywhere in a word ("хуй" is not: рахуйте, "ёб": учёба)
BLOCK_SUBSTR = {
    "uk": ["пизд", "пізд", "залуп", "підор", "підар", "шльондр", "шлюх", "гандон", "гондон",
           "мудак", "мудил", "дроч", "йоба", "долбо"],
    "ru": ["пизд", "залуп", "пидор", "пидар", "пидр", "шлюх", "гандон", "гондон", "мудак",
           "мудил", "дроч", "долбо"],
    "en": ["fuck", "shit", "nigg", "fagg", "motherf", "asshole", "bitch", "whore", "slut",
           "dickhead", "cocksuck", "porn"],
}
# Stems at the start of a word, after a verb prefix at most
BLOCK_RE = {
    "uk": re.compile(r"^((на|по|за|від|до|ні|не|о|ох|при|роз|ви|у|під|недо)?(ху[йєїяюеи]|[еєї]б)"
                     r"|бля($|д|т)|сук[аиуо]$|сукою$|сучк[аиуо]?$|сучкою$|сучар)"),
    "ru": re.compile(r"^((на|по|за|от|отъ|до|ни|не|о|ох|при|раз|разъ|вы|у|под|подъ|съ|въ|недо)?"
                     r"(ху[йеёяюи]|[её]б)|бля($|д|т)|сук[аиуео]$|сукой$|сучк[аиуе]?$|сучкой$|сучар)"),
    "en": re.compile(r"^(fag|fags|dick|dicks|cock|cocks|pussy|pussies|tits|cunts?|cunty|twats?"
                     r"|wank|wanks|wanker|wankers|wanking|retard|retards|retarded)$"),
}
def blocked(lang, w):
    return any(s in w for s in BLOCK_SUBSTR[lang]) or bool(BLOCK_RE[lang].search(w))


def deletions(w):
    return {w[:i] + w[i + 1:] for i in range(len(w))}


def one_edit_apart(a, b):
    """True if b is a, give or take one letter (added, dropped, changed, or two swapped)."""
    if a == b or abs(len(a) - len(b)) > 1:
        return False
    if len(a) == len(b):
        diff = [i for i in range(len(a)) if a[i] != b[i]]
        return len(diff) == 1 or (len(diff) == 2 and diff[1] == diff[0] + 1
                                  and a[diff[0]] == b[diff[1]] and a[diff[1]] == b[diff[0]])
    if len(a) > len(b):
        a, b = b, a
    return a in deletions(b)
