import sys as _sys

_sys.dont_write_bytecode = True
if _TOOLS not in _sys.path:
    _sys.path.insert(0, _TOOLS)
import gen_sound_sets as _gss

_gss.write(ROOT, put)
