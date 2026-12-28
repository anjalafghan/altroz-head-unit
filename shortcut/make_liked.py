"""Builds the "Play my liked songs" iPhone shortcut. Usage: make_liked.py <the unit's address> <file>. Speaks only when something went wrong, so the music is not talked over."""
import plistlib,uuid,sys
O='\ufffc'; A='is.workflow.actions.'; ids={k:str(uuid.uuid4()).upper() for k in ('addr','said','text')}; label={'addr':'Text','said':'Contents of URL','text':'Text'}
def var(k): return {'Type':'ActionOutput','OutputUUID':ids[k],'OutputName':label[k]}
def one(k): return {'Value':var(k),'WFSerializationType':'WFTextTokenAttachment'}
def text(*p):
    s='';a={}
    for x in p:
        if x.startswith('$'): a['{%d, 1}'%len(s)]=var(x[1:]); s+=O
        else: s+=x
    return {'Value':{'string':s,'attachmentsByRange':a},'WFSerializationType':'WFTextTokenString'}
def act(i,p,k=None):
    if k: p['UUID']=ids[k]
    return {'WFWorkflowActionIdentifier':A+i,'WFWorkflowActionParameters':p}
g={'GroupingIdentifier':str(uuid.uuid4()).upper()}
acts=[act('comment',{'WFCommentActionText':"The car's address, the same one as in Send to car."}),
 act('gettext',{'WFTextActionText':sys.argv[1]},'addr'), act('downloadurl',{'WFURL':text('http://','$addr',':8765/liked')},'said'), act('gettext',{'WFTextActionText':text('$said')},'text'),
 act('conditional',{**g,'WFControlFlowMode':0,'WFCondition':99,'WFConditionalActionString':'Playing','WFInput':{'Type':'Variable','Variable':one('text')}}), act('nothing',{}),
 act('conditional',{**g,'WFControlFlowMode':1}), act('showresult',{'Text':text('$text')}), act('conditional',{**g,'WFControlFlowMode':2})]
plistlib.dump({'WFWorkflowActions':acts,'WFWorkflowClientVersion':'2607.0.2','WFWorkflowMinimumClientVersion':900,'WFWorkflowMinimumClientVersionString':'900','WFWorkflowHasShortcutInputVariables':False,'WFWorkflowIcon':{'WFWorkflowIconStartColor':431817727,'WFWorkflowIconGlyphNumber':59448},'WFWorkflowImportQuestions':[],'WFWorkflowInputContentItemClasses':[],'WFWorkflowOutputContentItemClasses':[],'WFWorkflowTypes':[],'WFQuickActionSurfaces':[]},open(sys.argv[2],'wb'),fmt=plistlib.FMT_BINARY)
