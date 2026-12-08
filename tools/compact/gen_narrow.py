# Generates res/xml-<qual>/kbd_compact_narrow.xml: the compact layout with 11 columns, for
# narrow phones in portrait (setting "pref_narrow_rows"). For Ukrainian and Russian, whose
# 33 letters make three rows of 11: the 12th letter of the top row and the key left of 1
# move down into the third row, Shift and Enter into the bottom row, and the arrows give
# way (the navigation extension row has them). The bottom row keeps the space bar in the
# middle: four columns either side, Alt right of it. res/xml/kbd_compact_narrow.xml is the
# English compact layout as it is, for the other languages, which keep 12 columns.
# Usage: python3 tools/compact/gen_narrow.py app/src/main/res
import re, sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).parent))
import keymaps as K

res = pathlib.Path(sys.argv[1])
LOCALES = ["uk", "ru"]
U = 100 / 11  # one column, %p
NUM_POPUPS = ["`", "@~", "#-", "$_", "=", "^+", "&{", "}", "[", "]"]

english = (res / "xml/kbd_compact.xml").read_text()
header = english[:english.index("<Keyboard")]
rows = re.findall(r"    <Row.*?</Row>\n", english, re.S)
num_row, bottom_row = rows[1], rows[-1]
delete_key = num_row[num_row.index('        <Key\n            android:codes="@integer/key_delete"'):
                     num_row.index("    </Row>")]


def pct(units):
    return f"{units * U:.8f}%p"


def bottom_key(code, units, edge=None):
    """A key of the English bottom row, by its code, at a width in columns."""
    m = re.search(r'        <Key\n(?:(?!/>).)*?android:codes="@integer/' + code + r'".*?/>\n',
                  bottom_row, re.S)
    k = re.sub(r'\n\s*android:keyWidth="[^"]*"', "", m.group(0))
    k = re.sub(r'\n\s*android:keyEdgeFlags="[^"]*"', "", k)
    extra = f'\n            android:keyWidth="{pct(units)}"'
    if edge:
        extra += f'\n            android:keyEdgeFlags="{edge}"'
    return k.replace(" />\n", extra + " />\n", 1)


def attr(text):
    """Literal text for a popupCharacters attribute (AAPT escapes + XML entities)."""
    out = text.replace("\\", "\\\\").replace("'", "\\'").replace('"', '\\"')
    if out[:1] in ("@", "?"):
        out = "\\" + out
    return out.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace('"', "&quot;")


def key(pos, edge=None, popup=None, width=None):
    p = popup if popup is not None else f"@string/key_{pos}_alt"
    s = (f'        <Key\n            android:keyLabel="@string/key_{pos}_main"\n'
         f'            android:shiftLabel="@string/key_{pos}_shift"\n'
         f'            android:popupKeyboard="@xml/kbd_popup_template"\n'
         f'            android:popupCharacters="{p}"')
    if width:
        s += f'\n            android:keyWidth="{width}"'
    if edge:
        s += f'\n            android:keyEdgeFlags="{edge}"'
    return s + " />\n"


def build(qual):
    km = K.keymap(res, qual)
    compact = (res / f"xml-{qual}/kbd_compact.xml").read_text()
    ext_row = re.findall(r"    <Row.*?</Row>\n", compact, re.S)[0]
    num = "".join(key(f"ae{i:02d}", popup=attr(NUM_POPUPS[i - 1]), edge="left" if i == 1 else None)
                  for i in range(1, 11))
    r1 = "".join(key(f"ad{i:02d}", edge="left" if i == 1 else ("right" if i == 11 else None))
                 for i in range(1, 12))
    r2 = "".join(key(f"ac{i:02d}", edge="left" if i == 1 else ("right" if i == 11 else None))
                 for i in range(1, 12))
    # я..ю, then the top row's 12th letter (ї, ъ) and the key left of 1 (', ё)
    r3 = "".join(key(f"ab{i:02d}", edge="left" if i == 1 else None) for i in range(1, 10))
    r3 += key("ad12") + key("tlde", edge="right")
    shift = ('        <Key\n            android:codes="@integer/key_shift"\n'
             '            android:keyIcon="@drawable/sym_keyboard_shift"\n'
             '            android:iconPreview="@drawable/sym_keyboard_feedback_shift"\n'
             '            android:isModifier="true"\n            android:isSticky="true"\n'
             f'            android:keyWidth="{pct(1)}"\n'
             '            android:keyEdgeFlags="left" />\n')
    enter = ('        <Key\n            android:codes="@integer/key_return"\n'
             '            android:keyIcon="@drawable/sym_keyboard_return"\n'
             '            android:iconPreview="@drawable/sym_keyboard_feedback_return"\n'
             '            android:isModifier="true"\n'
             f'            android:keyWidth="{pct(2)}"\n'
             '            android:keyEdgeFlags="right" />\n')
    bottom = ('    <Row android:rowEdgeFlags="bottom">\n' + shift
              + bottom_key("key_fn", 1) + bottom_key("key_ctrl_left", 1)
              + bottom_key("key_tab", 1)
              + bottom_key("key_space", 3)
              + bottom_key("key_alt_left", 1)
              + key("ab10", popup=attr(",;:/?!'\"<>"), width=pct(1))
              + enter + "    </Row>\n")
    return header + f'''<!--
    Compact layout with 11 columns for narrow phones (setting "pref_narrow_rows"), from this
    locale's keymap. Generated by tools/compact/gen_narrow.py, do not edit.
-->
<Keyboard
    xmlns:android="http://schemas.android.com/apk/res-auto"
    android:keyWidth="{pct(1)}"
    android:horizontalGap="0px"
    android:verticalGap="0px"
    android:verticalPad="@dimen/key_vertical_pad_compact"
    android:layoutRows="5"
    android:layoutColumns="11"
 >
''' + ext_row + '\n    <Row>\n' + num + delete_key + "    </Row>\n" \
        + "    <Row>\n" + r1 + "    </Row>\n" + "    <Row>\n" + r2 + "    </Row>\n" \
        + "    <Row>\n" + r3 + "    </Row>\n" + bottom + "</Keyboard>\n"


for q in LOCALES:
    (res / f"xml-{q}" / "kbd_compact_narrow.xml").write_text(build(q))
    print(q, "ok")
# the other languages: their own compact layout (KeyboardSwitcher uses this one only for uk, ru)
(res / "xml/kbd_compact_narrow.xml").write_text(english)
