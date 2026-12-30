#!/usr/bin/env python3
"""Check pack icons, localization and metadata in sources or supplied release JARs."""
import json
from pathlib import Path
import re
import struct
import sys
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1] / 'common/src/main/resources'
FORMATS = {
    '1.21.1': (34, 48),
    '1.21.11': ([75, 0], [94, 1]),
    '26.2': ([88, 0], [107, 1]),
    '26.3': ([97, 1], [121, 0]),
    '26.4': ([104, 0], [129, 0]),
}


def verify(read, formats):
    languages = {lang: json.loads(read(f'assets/vivid_move/lang/{lang}.json'))
                 for lang in ('en_us', 'zh_cn')}
    logo = read('assets/vivid_move/logo_vivid.png')
    for kind, pack, expected in zip(('default', 'combat'),
                                    ('vivid_move_default', 'vivid_move_combat'), formats):
        prefix = f'resourcepacks/{pack}/'
        icon = read(prefix + 'pack.png')
        assert icon == logo, f'{pack}: must use the existing mod logo'
        assert icon[:8] == b'\x89PNG\r\n\x1a\n', f'{pack}: invalid PNG'
        width, height = struct.unpack('>II', icon[16:24])
        assert width == height and width > 0, f'{pack}: icon must be square'
        metadata = json.loads(read(prefix + 'pack.mcmeta'))['pack']
        if isinstance(expected, list):
            assert metadata['min_format'] == metadata['max_format'] == expected, pack
            assert 'pack_format' not in metadata, pack
        else:
            assert metadata['pack_format'] == expected, pack
        description = metadata['description']
        key = f'pack.vivid_move.{kind}.description'
        assert description['translate'] == key, pack
        assert description['fallback'] == languages['en_us'][key], pack
        for language in languages.values():
            assert language[key].strip() and language[f'pack.vivid_move.{kind}.title'].strip(), pack


def verify_mod_icon(read, minecraft):
    try:
        metadata = read('META-INF/neoforge.mods.toml').decode('utf-8')
    except (KeyError, FileNotFoundError):
        return  # Fabric-only archives use fabric.mod.json's existing icon entry.
    artwork = dict(re.findall(r'(?m)^(logoFile|iconFile|bannerFile)="([^"]+)"$', metadata))
    expected = 'iconFile' if minecraft in ('26.2', '26.3', '26.4') else 'logoFile'
    assert expected in artwork, f'{minecraft}: missing {expected}'
    if minecraft in ('26.2', '26.3', '26.4'):
        assert 'logoFile' not in artwork, f'{minecraft} must not emit deprecated logoFile metadata'
    icon = read(artwork[expected])
    assert icon[:8] == b'\x89PNG\r\n\x1a\n', f'{minecraft}: missing or invalid mod icon'
    width, height = struct.unpack('>II', icon[16:24])
    assert width == height and width > 0, f'{minecraft}: mod icon must be square'


if __name__ == '__main__':
    verify(lambda name: (ROOT / name).read_bytes(), FORMATS['1.21.1'])
    print('PASS: source pack icons, descriptions, fallbacks and English/Chinese titles')
    for argument in sys.argv[1:]:
        path = Path(argument)
        match = re.search(r'-mc(1\.21\.1|1\.21\.11|26\.2|26\.3|26\.4)\.jar$', path.name)
        assert match, f'Unknown game version: {path}'
        with ZipFile(path) as archive:
            assert archive.testzip() is None, path
            verify(archive.read, FORMATS[match.group(1)])
            verify_mod_icon(archive.read, match.group(1))
        print(f'PASS: {path.name}')
