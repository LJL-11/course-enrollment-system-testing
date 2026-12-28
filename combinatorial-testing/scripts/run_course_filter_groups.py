"""Run each course-filter group in a clean JVM, using the compiled Maven project."""
import argparse
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]

def run(args):
    out=args.output.resolve()
    for group in ('full3','pair3','full6','pair6','supplement','all'):
        dest=out/group
        dest.mkdir(parents=True,exist_ok=True)
        select=('--select-class','com.courseenrollment.CourseManagementServiceTest') if group=='all' else (
            '--select-method','com.courseenrollment.CourseManagementServiceTest#advancedFilters(com.courseenrollment.CaseBook$Row)')
        import os
        cp=os.pathsep.join((str(ROOT/'target/classes'),str(ROOT/'target/test-classes'),str(args.commons_csv.resolve())))
        java=[args.java,'-Dfile.encoding=UTF-8']
        with (dest/'console.log').open('w',encoding='utf-8') as log:
            subprocess.run([*java,f'-Dcourse.filter.group={group}',
                f'-javaagent:target/jacoco-agent.jar=destfile={dest/"jacoco.exec"},append=false,includes=com.courseenrollment.*',
                '-jar',str(args.junit_console.resolve()),'--class-path',cp,*select,
                '--reports-dir',str(dest/'junit'),'--disable-ansi-colors'],cwd=ROOT,stdout=log,stderr=subprocess.STDOUT,check=True)
        with (dest/'jacoco.log').open('w',encoding='utf-8') as log:
            subprocess.run([*java,'-jar',str(args.jacoco_cli.resolve()),'report',str(dest/'jacoco.exec'),
                '--classfiles','target/classes','--sourcefiles','src/main/java','--xml',str(dest/'jacoco.xml'),
                '--html',str(dest/'html')],cwd=ROOT,stdout=log,stderr=subprocess.STDOUT,check=True)
        print(group, 'completed')

if __name__=='__main__':
    p=argparse.ArgumentParser()
    p.add_argument('--java',default='java')
    p.add_argument('--junit-console',required=True,type=Path)
    p.add_argument('--jacoco-cli',required=True,type=Path)
    p.add_argument('--commons-csv',required=True,type=Path)
    p.add_argument('--output',default=Path('target/course-filter-runs'),type=Path)
    run(p.parse_args())
