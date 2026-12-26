import importlib.util as _ilu
import os as _os
_spec = _ilu.spec_from_file_location("bulwark_addon_styles", _os.path.join(_TOOLS, "addon_styles.py"))
_addon = _ilu.module_from_spec(_spec)
_spec.loader.exec_module(_addon)
for _modid, _item, _style, _why in _addon.ROWS:
    put(D("recipe/compat/style_card_%s.json" % _modid), _addon.recipe(_modid, _item, _style))
