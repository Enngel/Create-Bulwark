import importlib.util as _ponder_ilu

_ponder_spec = _ponder_ilu.spec_from_file_location("gen_ponder", os.path.join(_TOOLS, "gen_ponder.py"))
_ponder_mod = _ponder_ilu.module_from_spec(_ponder_spec)
_ponder_spec.loader.exec_module(_ponder_mod)
_ponder_mod.write(ROOT)
