"""Collect coverage for independent JUnit JVM runs from JaCoCo XML and JUnit XML."""
import argparse,csv,pathlib,xml.etree.ElementTree as ET

def counters(node, key):
    c=next(c for c in node.findall('counter') if c.attrib['type']==key)
    hit=int(c.attrib['covered'])
    return hit,hit+int(c.attrib['missed'])

def collect(root,out):
    results=[]
    for group in ('full3','pair3','full6','pair6','supplement','all'):
        folder=root/group
        report=ET.parse(folder/'jacoco.xml').getroot()
        clazz=next(c for c in report.findall('.//class') if c.attrib['name']=='com/courseenrollment/service/CourseManagementService')
        predicate=next(c for c in clazz.findall('method') if c.attrib['name'].startswith('lambda$getCoursesWithAdvancedFilters'))
        junit=ET.parse(folder/'junit/TEST-junit-jupiter.xml').getroot()
        totals=[int(junit.attrib.get(k,0)) for k in ('tests','failures','errors','skipped')]
        item=dict(group=group,tests=totals[0],passed=totals[0]-sum(totals[1:]),failed=totals[1],errors=totals[2],skipped=totals[3])
        for prefix,node in (('class',clazz),('predicate',predicate)):
            for name,key in (('instructions','INSTRUCTION'),('branches','BRANCH')):
                hit,total=counters(node,key)
                item[f'{prefix}_{name}_hit']=hit
                item[f'{prefix}_{name}_total']=total
        results.append(item)
    with out.open('w',encoding='utf-8-sig',newline='') as stream:
        writer=csv.DictWriter(stream,fieldnames=list(results[0]),lineterminator="\n")
        writer.writeheader()
        writer.writerows(results)

if __name__=='__main__':
    parser=argparse.ArgumentParser()
    parser.add_argument('run_dir',type=pathlib.Path)
    parser.add_argument('output',type=pathlib.Path)
    args=parser.parse_args()
    collect(args.run_dir,args.output)
