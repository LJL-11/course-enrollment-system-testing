"""Rebuild the course-filter study, verify pair coverage and design targeted extensions."""
import argparse
import csv
import itertools
from pathlib import Path
from tempfile import TemporaryDirectory

from design import covered, interactions
from generate import Book

ROOT = Path(__file__).resolve().parents[1]
LABELS = ['专业','学分','只看有位','限定一级','教师含王','关键词基础']

def read(path):
    with path.open(encoding='utf-8-sig', newline='') as stream:
        return list(csv.DictReader(stream))

def write(path, rows):
    with path.open('w', encoding='utf-8', newline='') as stream:
        writer = csv.DictWriter(stream, fieldnames=list(rows[0]), lineterminator='\n')
        writer.writeheader()
        writer.writerows(rows)

def bits(row):
    return tuple(map(int, row['bits']))

def generate_extensions(root):
    cases, analysis = root / 'cases', root / 'analysis'
    # Rebuild just this module without changing other members' data.
    with TemporaryDirectory() as tmp:
        book = Book(Path(tmp))
        book.filters()
        for n in (3, 6):
            name = f'filter{n}.csv'
            regenerated = read(Path(tmp) / 'cases' / name)
            original = read(cases / name)
            if regenerated != original:
                raise ValueError(f'{name} differs from the agreed case book')
    witnesses = []
    supplemental = []
    for n in (3, 6):
        rows = read(cases / f'filter{n}.csv')
        full = [r for r in rows if r['group'] == '全量复核']
        pair = [r for r in rows if r['group'] == '两两抽样']
        assert len(full) == 2**n and len({bits(r) for r in full}) == len(full)
        assert covered(map(bits,full)) == covered(map(bits,pair))
        for a, b in itertools.combinations(range(n), 2):
            for x, y in itertools.product((0,1), repeat=2):
                hit = [r['id'] for r in pair if (bits(r)[a],bits(r)[b]) == (x,y)]
                assert hit
                witnesses.append(dict(model=f'filter{n}',factor_a=LABELS[a],value_a=x,factor_b=LABELS[b],value_b=y,witness=' '.join(hit)))
        known = covered(map(bits,pair),3)
        omitted = [r for r in full if bits(r) not in {bits(s) for s in pair}]
        if n == 3:
            selected = [r for r in omitted if r['expected'] == '无']
        else:
            selected = []
            for outcome in ('无','nonempty','any','any'):
                choices = [r for r in omitted if r not in selected and (outcome=='any' or (r['expected']=='无')==(outcome=='无'))]
                pick = max(choices,key=lambda r:len(interactions(bits(r),3)-known))
                selected.append(pick)
                known |= interactions(bits(pick),3)
        for i,r in enumerate(selected,1):
            extension = dict(r)
            extension.update(id=f'SH{n}{i:02}',group='高阶补充',pairwise='否',reference=r['id'])
            supplemental.append(extension)

    boundary = [
        ('credits','0','无','低于课程数据的最低学分'),
        ('credits','-1','无','负学分作为不存在的查询值'),
        ('credits','1','无','最低已开课程2学分的下邻值'),
        ('credits','4','无','最高已开课程3学分的上邻值'),
        ('level','0','无','最低已开年级1的下邻值'),
        ('level','2','操作系统、数学分析','最高已开年级2，匹配两门'),
        ('level','3','无','最高已开年级2的上邻值'),
        ('major','不存在专业','无','不匹配专业等价类'),
        ('searchQuery','','软件测试、操作系统、离散数学、数学分析、数论基础','空关键词'),
        ('instructor','不存在教师','无','不匹配教师等价类'),
        ('availableOnly','是','软件测试、数论基础','余量0、1、2在同一目录内验证'),
        ('availableOnly','否','软件测试、操作系统、离散数学、数学分析、数论基础','不开启有位限制'),
        ('searchQuery','王','软件测试、离散数学','关键词经教师字段命中'),
        ('searchQuery','进程','操作系统','关键词经课程描述字段命中'),
    ]
    for i,(key,value,expected,reason) in enumerate(boundary,1):
        row = {k:'' for k in supplemental[0]}
        row.update(id=f'SB{i:02}',requirement='R03',model='边界与等价类',group='边界补充',pairwise='不适用',
                   setup='固定五门课程',action=reason,expected=expected)
        row[key]=value
        supplemental.append(row)
    # Keep the 20 additional study rows outside the frozen classroom case book.
    for directory in (cases, analysis):
        (directory / 'extended').mkdir(parents=True, exist_ok=True)
    write(cases/'extended/filter-supplement.csv', supplemental)
    write(analysis/'extended/course-filter-pair-witnesses.csv', witnesses)
    print(f'{len(witnesses)} pair interactions verified; {len(supplemental)} extension cases generated')

if __name__=='__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--root', type=Path, default=ROOT, help='Generated cases/ and analysis/ directory')
    generate_extensions(parser.parse_args().root.resolve())
