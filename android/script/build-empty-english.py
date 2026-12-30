# SPDX-License-Identifier: GPL-3.0-or-later
"""Derive lowercase word preferences only from the already attributed keyboard dictionaries.
Run from android/ with python script/build-empty-english.py . No network and no typed personal records.
"""
from pathlib import Path
import re,hashlib,collections
def export(assets,out):
 e=assets/'english_continuation.tsv'
 assert hashlib.sha256(e.read_bytes()).hexdigest()=='76fc1862e6a1971e3b140aeb2ae77da2af3518835eeab5d2c72d1a6bb8029944'
 allowed=set()
 for dictionary in ['en_dicts/en','en_dicts/suishen_english_exact','suishen_english_supplement']:
  text=(assets/'rime'/(dictionary+'.dict.yaml')).read_text('utf8').split('...\n')[-1]
  for line in text.splitlines():
   parts=line.split('\t')
   if len(parts)>=2 and parts[0]==parts[1]and re.fullmatch('[a-z]{2,8}',parts[0]):
    allowed.add(parts[0])
 score=collections.Counter()
 for s in e.read_text('utf8').splitlines():
  if s.startswith('#'):continue
  for i,v in enumerate(s.split('\t')[1:4]):
   if v in allowed:score[v]+=3-i
 # Avoid offensive unsolicited alternatives. Never suppress any typed word.
 exclude=set('arse shit shits porn sex fuck fucks fucking ass asshole damn stupid bitch hell idiot boobs butt dick cunt slut whore bastard sexy piss cock crap'.split())
 table={k:s for k,s in sorted(score.items())if s>=3 and k not in exclude}
 assert len(table)>=4000
 with out.open('x',encoding='utf8',newline='\n') as f:
  f.write('-- Lowercase dictionary entries weighted by next-word list positions only.\n')
  f.write('-- Derived from english_continuation.tsv. Tatoeba contributors, CC BY 2.0 FR and CC0.\n')
  f.write('-- See ENGLISH-CONTINUATION.md and script/build-empty-english.py. No typed history.\n')
  f.write('return {\n')
  for k,v in table.items():f.write('["'+k+'"]='+str(v)+',\n')
  f.write('}\n')
 print(len(table),out.stat().st_size,hashlib.sha256(out.read_bytes()).hexdigest())
if __name__=='__main__':
 assets=Path('app/src/main/assets')
 export(assets,assets/'rime/lua/suishen_short_english.lua')
