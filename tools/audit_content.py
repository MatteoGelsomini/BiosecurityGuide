#!/usr/bin/env python3
"""Audit only explicitly cited public sources; never enumerate the personal Certs directory."""
import argparse
import hashlib
import json
from pathlib import Path, PurePosixPath

ROOT = Path(__file__).resolve().parents[1]


def audit(source_root: Path):
    source_root = source_root.resolve(strict=True)
    documents = {}
    for topic in sorted((ROOT / 'content/topics').glob('*/*.md')):
        meta = json.loads(topic.read_text().split('---', 2)[1])
        for source in meta['sources']:
            name = source['file']
            parts = PurePosixPath(name).parts
            if not parts or name.startswith('/') or '\\' in name or ':' in name or any(
                p.lower() in {'..', 'certs', 'certificates'} for p in parts
            ):
                raise ValueError(f'Forbidden source path in {meta["id"]}')
            current = source_root
            for part in parts:
                current /= part
                if current.is_symlink():
                    raise ValueError(f'Source symlinks are not allowed: {name}')
            digest = hashlib.sha256(current.read_bytes()).hexdigest()
            row = documents.setdefault(name, {'file': name, 'sha256': digest, 'topics': []})
            if digest != row['sha256']:
                raise ValueError(f'Source changed during audit: {name}')
            row['topics'].append(meta['id'])
    return {'scope': 'Public documents cited by the guide. Personal certificates excluded.',
            'sources': [documents[name] for name in sorted(documents)]}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--source-root', type=Path, required=True)
    parser.add_argument('--write', action='store_true')
    args = parser.parse_args()
    result = audit(args.source_root)
    manifest = ROOT / 'content/source-manifest.json'
    if args.write:
        manifest.write_text(json.dumps(result, indent=2, ensure_ascii=False) + '\n')
    elif json.loads(manifest.read_text()) != result:
        raise SystemExit('Source manifest differs; review the source changes before updating it.')
    print(f'Verified {len(result["sources"])} cited public sources; no personal certificate paths accessed.')


if __name__ == '__main__':
    main()
