"""Builds the "Send to car" iPhone shortcut. The unit's address is in the first step only."""
import plistlib,uuid,sys
O='\ufffc'; A='is.workflow.actions.'
ids={k:str(uuid.uuid4()).upper() for k in 'addr link said name find first lat lon sent'.split()}
label={'addr':'Text','link':'URL Encoded Text','said':'Text','name':'Contents of URL','find':'Local Businesses','first':'Item from List','lat':'Latitude','lon':'Longitude','sent':'Contents of URL'}
def var(k): return {'Type':'ExtensionInput'} if k=='input' else {'Type':'ActionOutput','OutputUUID':ids[k],'OutputName':label[k]}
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
def stop(words):
    g=str(uuid.uuid4()).upper(); base={'GroupingIdentifier':g}
    return [act('conditional',{**base,'WFControlFlowMode':0,'WFCondition':99,'WFConditionalActionString':words,'WFInput':{'Type':'Variable','Variable':one('said')}}),
     act('notification',{'WFNotificationActionBody':text('$said'),'WFNotificationActionTitle':'Send to car'}), act('exit',{}), act('conditional',{**base,'WFControlFlowMode':2})]
acts=[
 act('comment',{'WFCommentActionText':"The car's address. If it stops working, open Maps on the car screen and copy the address from the bottom into the Text below."}),
 act('gettext',{'WFTextActionText':sys.argv[1]},'addr'),
 act('urlencode',{'WFInput':text('$input'),'WFEncodeMode':'Encode'},'link'),
 act('downloadurl',{'WFURL':text('http://','$addr',':8765/name?u=','$link')},'name'),
 act('gettext',{'WFTextActionText':text('$name')},'said'),
 *stop('No link arrived'), *stop('That link has no'), *stop('The car could not'),
 act('searchlocalbusinesses',{'WFSearchQuery':text('$said'),'WFInput':{'isCurrentLocation':True},'WFSearchRadius':{'Value':{'Magnitude':'50','Unit':'km'},'WFSerializationType':'WFQuantityFieldValue'}},'find'),
 act('getitemfromlist',{'WFInput':one('find'),'WFItemSpecifier':'First Item'},'first'),
 act('properties.locations',{'WFInput':one('first'),'WFContentItemPropertyName':'Latitude'},'lat'),
 act('properties.locations',{'WFInput':one('first'),'WFContentItemPropertyName':'Longitude'},'lon'),
 act('downloadurl',{'WFURL':text('http://','$addr',':8765/go?lat=','$lat','&lon=','$lon','&u=','$link')},'sent'),
 act('notification',{'WFNotificationActionBody':text('$sent'),'WFNotificationActionTitle':'Send to car'}),
]
plistlib.dump({'WFWorkflowActions':acts,'WFWorkflowClientVersion':'2607.0.2','WFWorkflowMinimumClientVersion':900,'WFWorkflowMinimumClientVersionString':'900','WFWorkflowHasShortcutInputVariables':True,'WFWorkflowIcon':{'WFWorkflowIconStartColor':463140863,'WFWorkflowIconGlyphNumber':59511},'WFWorkflowImportQuestions':[],'WFWorkflowInputContentItemClasses':['WF%sContentItem'%x for x in 'App AppStoreApp Article Contact Date EmailAddress Folder GenericFile Image iTunesProduct Location DCMapsLink AVAsset PDF PhoneNumber RichText SafariWebPage String URL'.split()],'WFWorkflowOutputContentItemClasses':[],'WFWorkflowTypes':['ActionExtension'],'WFQuickActionSurfaces':[]},open(sys.argv[2],'wb'),fmt=plistlib.FMT_BINARY)
