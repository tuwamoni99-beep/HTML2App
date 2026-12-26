(function(){
const originalOpenPerson=window.openPerson;
window.openPerson=function(type){originalOpenPerson();if(type){document.getElementById('ptype').value=type;}};
window.render=function(){
document.getElementById('store').value=db.store||'বিসমিল্লাহ স্টোর';
sums();
const q=document.getElementById('search').value.toLowerCase();
function card(p){return '<div class="item"><div class="itemtop"><div><b>'+esc(p.name)+'</b><div class="muted">'+esc(p.phone)+'</div></div><b class="'+(balance(p.id)>=0?'red':'green')+'">'+money(Math.abs(balance(p.id)))+(balance(p.id)>=0?' পাবো':' দেবো')+'</b></div><div class="actions"><button onclick="openLedger('+JSON.stringify(p.id)+')">খাতা খুলুন</button><button class="secondary" onclick="shareBalance('+JSON.stringify(p.id)+')">রসিদ পাঠান</button></div></div>';}
const customers=db.people.filter(p=>p.type==='customer'&&(p.name+p.phone).toLowerCase().includes(q));
const suppliers=db.people.filter(p=>p.type==='supplier'&&(p.name+p.phone).toLowerCase().includes(q));
document.getElementById('customers').innerHTML=customers.map(card).join('')||'<p class="note">কোনো কাস্টমার যোগ করা হয়নি।</p>';
document.getElementById('suppliers').innerHTML=suppliers.map(card).join('')||'<p class="note">কোনো সাপ্লায়ার যোগ করা হয়নি।</p>';
renderCash();renderReport();renderProducts();fillTradeSelects();renderTradeHistory();
};
window.render();
})();

/* Extra inventory features: starter catalogue, reorder alerts, expiry tracking and product editor. */
(function(){
 const catalog=[
 ['চাল','কেজি'],['মিনিকেট চাল','কেজি'],['নাজিরশাইল চাল','কেজি'],['মোটা চাল','কেজি'],['আটা','কেজি'],['ময়দা','কেজি'],['সুজি','কেজি'],['ডাল','কেজি'],['মসুর ডাল','কেজি'],['মুগ ডাল','কেজি'],['ছোলা','কেজি'],['বুট','কেজি'],['মটর ডাল','কেজি'],['চিনি','কেজি'],['লবণ','কেজি'],['সয়াবিন তেল','লিটার'],['সরিষার তেল','লিটার'],['পাম তেল','লিটার'],['ঘি','কেজি'],['চা পাতা','প্যাকেট'],['কফি','প্যাকেট'],['দুধ গুঁড়া','প্যাকেট'],['তরল দুধ','লিটার'],['কনডেন্সড মিল্ক','ক্যান'],['মুড়ি','কেজি'],['চিড়া','কেজি'],['খই','কেজি'],['সেমাই','প্যাকেট'],['নুডলস','প্যাকেট'],['পাস্তা','প্যাকেট'],['বিস্কুট','প্যাকেট'],['টোস্ট বিস্কুট','প্যাকেট'],['কেক','পিস'],['পাউরুটি','পিস'],['পাউরুটি ছোট','পিস'],['চানাচুর','প্যাকেট'],['চিপস','প্যাকেট'],['বাদাম','কেজি'],['খেজুর','কেজি'],['কিসমিস','কেজি'],['মসলা হলুদ','প্যাকেট'],['মসলা মরিচ','প্যাকেট'],['ধনিয়া গুঁড়া','প্যাকেট'],['জিরা','প্যাকেট'],['গরম মসলা','প্যাকেট'],['আদা','কেজি'],['রসুন','কেজি'],['পেঁয়াজ','কেজি'],['আলু','কেজি'],['ডিম','পিস'],['সাবান গোসল','পিস'],['কাপড় কাচার সাবান','পিস'],['ডিটারজেন্ট পাউডার','প্যাকেট'],['ডিশওয়াশ','পিস'],['শ্যাম্পু','প্যাকেট'],['টুথপেস্ট','পিস'],['টুথব্রাশ','পিস'],['নারিকেল তেল','পিস'],['পেট্রোলিয়াম জেলি','পিস'],['টিস্যু','প্যাকেট'],['টয়লেট টিস্যু','পিস'],['স্যানিটারি ন্যাপকিন','প্যাকেট'],['ডায়াপার','প্যাকেট'],['মশার কয়েল','প্যাকেট'],['মশার স্প্রে','পিস'],['ম্যাচ','প্যাকেট'],['মোমবাতি','পিস'],['ব্যাটারি','পিস'],['কলম','পিস'],['খাতা','পিস'],['পলিব্যাগ','প্যাকেট'],['পানি','বোতল'],['জুস','প্যাকেট'],['সফট ড্রিংকস','বোতল'],['সস','বোতল'],['আচার','বোতল'],['টমেটো কেচাপ','বোতল'],['শুকনা মরিচ','কেজি'],['তেজপাতা','প্যাকেট'],['দারুচিনি','প্যাকেট'],['এলাচ','প্যাকেট'],['লবঙ্গ','প্যাকেট'],['কাঁচা মরিচ','কেজি'],['লেবু','পিস']
 ];
 const categoryGroups={
  'চাল-আটা-শস্য':['চাল','মিনিকেট চাল','নাজিরশাইল চাল','মোটা চাল','আটা','ময়দা','সুজি','চিড়া','মুড়ি','খই','ভুট্টা','বার্লি','ওটস'],
  'ডাল-ছোলা':['ডাল','মসুর ডাল','মুগ ডাল','মাসকলাই ডাল','ছোলা','বুট','মটর ডাল','অড়হর ডাল','রাজমা','সাদা মটর'],
  'তেল-ঘি-চিনি-লবণ':['সয়াবিন তেল','সরিষার তেল','পাম তেল','ঘি','চিনি','লবণ','আখের গুড়','খেজুরের গুড়','মধু'],
  'মসলা':['মসলা হলুদ','মসলা মরিচ','ধনিয়া গুঁড়া','জিরা','গরম মসলা','শুকনা মরিচ','তেজপাতা','দারুচিনি','এলাচ','লবঙ্গ','গোলমরিচ','পাঁচফোড়ন','রাঁধুনি','জায়ফল','জয়ত্রী'],
  'নাস্তা-বিস্কুট':['বিস্কুট','টোস্ট বিস্কুট','কেক','পাউরুটি','পাউরুটি ছোট','চানাচুর','চিপস','বাদাম','পপকর্ন','ওয়েফার','ক্র্যাকার','টোস্ট','কুকিজ','চকলেট','লজেন্স'],
  'নুডলস-সেমাই-পাস্তা':['সেমাই','নুডলস','পাস্তা','ম্যাকারনি','সুপ'],
  'দুধ-চা-কফি':['চা পাতা','কফি','দুধ গুঁড়া','তরল দুধ','কনডেন্সড মিল্ক','মালাই','চকলেট ড্রিংক'],
  'পানীয়':['পানি','জুস','সফট ড্রিংকস','মৌসুমি পানীয়','এনার্জি ড্রিংক','শরবত'],
  'সস-আচার':['সস','আচার','টমেটো কেচাপ','সয়াসস','চিলি সস','ভিনেগার','মেয়োনিজ'],
  'তাজা বাজার':['আদা','রসুন','পেঁয়াজ','আলু','ডিম','কাঁচা মরিচ','লেবু','টমেটো','শসা','ধনেপাতা','গাজর','বেগুন','কাঁচা পেঁপে'],
  'সাবান-পরিষ্কারক':['সাবান গোসল','কাপড় কাচার সাবান','ডিটারজেন্ট পাউডার','ডিশওয়াশ','ফ্লোর ক্লিনার','টয়লেট ক্লিনার','ব্লিচিং পাউডার','হ্যান্ডওয়াশ'],
  'ব্যক্তিগত পরিচর্যা':['শ্যাম্পু','টুথপেস্ট','টুথব্রাশ','নারিকেল তেল','পেট্রোলিয়াম জেলি','স্যানিটারি ন্যাপকিন','ডায়াপার','ফেসওয়াশ','চিরুনি','শেভিং ব্লেড'],
  'টিস্যু-প্লাস্টিক':['টিস্যু','টয়লেট টিস্যু','পলিব্যাগ','কাগজের কাপ','অ্যালুমিনিয়াম ফয়েল','ক্লিং ফিল্ম'],
  'ঘরোয়া প্রয়োজন':['মশার কয়েল','মশার স্প্রে','ম্যাচ','মোমবাতি','ব্যাটারি','লাইটার','ঝাড়ু','স্কচ ব্রাইট','স্পঞ্জ'],
  'স্টেশনারি':['কলম','খাতা','পেন্সিল','রাবার','স্কেল','মার্কার','কাগজ'],
  'শিশু ও অন্যান্য':['জুস পাউডার','চুইংগাম','টফি','আইসক্রিম','বেবি ফুড']
 };
 const extraCatalog=[
  ['মাসকলাই ডাল','কেজি','ডাল-ছোলা'],['অড়হর ডাল','কেজি','ডাল-ছোলা'],['রাজমা','কেজি','ডাল-ছোলা'],['সাদা মটর','কেজি','ডাল-ছোলা'],
  ['ভুট্টা','কেজি','চাল-আটা-শস্য'],['বার্লি','কেজি','চাল-আটা-শস্য'],['ওটস','প্যাকেট','চাল-আটা-শস্য'],
  ['আখের গুড়','কেজি','তেল-ঘি-চিনি-লবণ'],['খেজুরের গুড়','কেজি','তেল-ঘি-চিনি-লবণ'],['মধু','বোতল','তেল-ঘি-চিনি-লবণ'],
  ['গোলমরিচ','প্যাকেট','মসলা'],['পাঁচফোড়ন','প্যাকেট','মসলা'],['রাঁধুনি','প্যাকেট','মসলা'],['জায়ফল','প্যাকেট','মসলা'],['জয়ত্রী','প্যাকেট','মসলা'],
  ['পপকর্ন','প্যাকেট','নাস্তা-বিস্কুট'],['ওয়েফার','প্যাকেট','নাস্তা-বিস্কুট'],['ক্র্যাকার','প্যাকেট','নাস্তা-বিস্কুট'],['টোস্ট','প্যাকেট','নাস্তা-বিস্কুট'],['কুকিজ','প্যাকেট','নাস্তা-বিস্কুট'],['চকলেট','পিস','নাস্তা-বিস্কুট'],['লজেন্স','প্যাকেট','নাস্তা-বিস্কুট'],
  ['ম্যাকারনি','প্যাকেট','নুডলস-সেমাই-পাস্তা'],['সুপ','প্যাকেট','নুডলস-সেমাই-পাস্তা'],
  ['মালাই','প্যাকেট','দুধ-চা-কফি'],['চকলেট ড্রিংক','প্যাকেট','দুধ-চা-কফি'],
  ['মৌসুমি পানীয়','বোতল','পানীয়'],['এনার্জি ড্রিংক','ক্যান','পানীয়'],['শরবত','বোতল','পানীয়'],
  ['সয়াসস','বোতল','সস-আচার'],['চিলি সস','বোতল','সস-আচার'],['ভিনেগার','বোতল','সস-আচার'],['মেয়োনিজ','বোতল','সস-আচার'],
  ['টমেটো','কেজি','তাজা বাজার'],['শসা','কেজি','তাজা বাজার'],['ধনেপাতা','আঁটি','তাজা বাজার'],['গাজর','কেজি','তাজা বাজার'],['বেগুন','কেজি','তাজা বাজার'],['কাঁচা পেঁপে','কেজি','তাজা বাজার'],
  ['ফ্লোর ক্লিনার','বোতল','সাবান-পরিষ্কারক'],['টয়লেট ক্লিনার','বোতল','সাবান-পরিষ্কারক'],['ব্লিচিং পাউডার','প্যাকেট','সাবান-পরিষ্কারক'],['হ্যান্ডওয়াশ','বোতল','সাবান-পরিষ্কারক'],
  ['ফেসওয়াশ','পিস','ব্যক্তিগত পরিচর্যা'],['চিরুনি','পিস','ব্যক্তিগত পরিচর্যা'],['শেভিং ব্লেড','প্যাকেট','ব্যক্তিগত পরিচর্যা'],
  ['কাগজের কাপ','প্যাকেট','টিস্যু-প্লাস্টিক'],['অ্যালুমিনিয়াম ফয়েল','রোল','টিস্যু-প্লাস্টিক'],['ক্লিং ফিল্ম','রোল','টিস্যু-প্লাস্টিক'],
  ['লাইটার','পিস','ঘরোয়া প্রয়োজন'],['ঝাড়ু','পিস','ঘরোয়া প্রয়োজন'],['স্কচ ব্রাইট','পিস','ঘরোয়া প্রয়োজন'],['স্পঞ্জ','পিস','ঘরোয়া প্রয়োজন'],
  ['পেন্সিল','পিস','স্টেশনারি'],['রাবার','পিস','স্টেশনারি'],['স্কেল','পিস','স্টেশনারি'],['মার্কার','পিস','স্টেশনারি'],['কাগজ','রিম','স্টেশনারি'],
  ['চুইংগাম','প্যাকেট','শিশু ও অন্যান্য'],['টফি','প্যাকেট','শিশু ও অন্যান্য'],['আইসক্রিম','পিস','শিশু ও অন্যান্য'],['বেবি ফুড','কৌটা','শিশু ও অন্যান্য']
 ];
 const categoryFor=name=>Object.keys(categoryGroups).find(cat=>categoryGroups[cat].includes(name))||'অন্যান্য';
 const allCatalog=catalog.map(x=>[x[0],x[1],categoryFor(x[0])]).concat(extraCatalog);
 let added=0;
 allCatalog.forEach((x,i)=>{
   const id='starter-'+(i+1);
   let existing=db.products.find(p=>p.id===id);
   if(!existing){
     if(db.products.some(p=>p.name===x[0]))return;
     db.products.push({id,name:x[0],barcode:'',unit:x[1],buy:0,sell:0,stock:0,minStock:5,expiry:'',category:x[2]});
     added++;
   }else if(!existing.category||existing.category==='সাধারণ'){
     existing.category=x[2];
   }
 });
 if(added||!localStorage.getItem(KEY))localStorage.setItem(KEY,JSON.stringify(db));
 const oldOpen=window.openProduct,oldSave=window.saveProduct,oldRender=window.render,oldProducts=window.renderProducts;
 window.openProduct=function(code){
   oldOpen(code);
   const body=document.getElementById('modalBody');
   if(body&&!body.querySelector('#prMinStock')){
     const actions=body.querySelector('.actions');
     const fields='<label>পণ্যের বিভাগ</label><input id="prCategory" placeholder="যেমন: চাল-ডাল, তেল, সাবান" value="সাধারণ"><label>কম স্টকের সতর্কসীমা</label><input id="prMinStock" type="number" min="0" step="any" value="5"><label>মেয়াদ শেষের তারিখ (থাকলে)</label><input id="prExpiry" type="date">';
     if(actions)actions.insertAdjacentHTML('beforebegin',fields);
   }
 };
 window.saveProduct=function(){
   const extra={category:document.getElementById('prCategory')?.value||'সাধারণ',minStock:Number(document.getElementById('prMinStock')?.value||5),expiry:document.getElementById('prExpiry')?.value||''};
   oldSave();
   const p=db.products[db.products.length-1];
   if(p){Object.assign(p,extra);save();}
 };
 window.editProduct=function(id){
   const p=db.products.find(x=>x.id===id);if(!p)return;
   modal('<h3>পণ্যের তথ্য পরিবর্তন</h3><label>পণ্যের নাম</label><input id="epName" value="'+esc(p.name)+'"><label>বারকোড</label><input id="epBarcode" value="'+esc(p.barcode||'')+'"><label>একক</label><select id="epUnit">'+['পিস','কেজি','গ্রাম','লিটার','মিলিলিটার','ডজন','বস্তা','প্যাকেট','কার্টন','বোতল','ক্যান'].map(u=>'<option '+(u===(p.unit||'পিস')?'selected':'')+'>'+u+'</option>').join('')+'</select><label>ক্রয়মূল্য</label><input id="epBuy" type="number" min="0" step="any" value="'+Number(p.buy||0)+'"><label>বিক্রয়মূল্য</label><input id="epSell" type="number" min="0" step="any" value="'+Number(p.sell||0)+'"><label>বর্তমান স্টক</label><input id="epStock" type="number" min="0" step="any" value="'+Number(p.stock||0)+'"><label>কম স্টকের সতর্কসীমা</label><input id="epMin" type="number" min="0" step="any" value="'+Number(p.minStock??5)+'"><label>বিভাগ</label><input id="epCategory" value="'+esc(p.category||'সাধারণ')+'"><label>মেয়াদ শেষের তারিখ</label><input id="epExpiry" type="date" value="'+esc(p.expiry||'')+'"><div class="actions"><button onclick="saveProductEdit('+JSON.stringify(id)+')">পরিবর্তন সংরক্ষণ</button><button class="secondary" onclick="closeModal()">বন্ধ</button></div>');
 };
 window.saveProductEdit=function(id){
   const p=db.products.find(x=>x.id===id);if(!p)return;
   const buy=Number(document.getElementById('epBuy').value),sell=Number(document.getElementById('epSell').value),stock=Number(document.getElementById('epStock').value),min=Number(document.getElementById('epMin').value);
   if(!document.getElementById('epName').value.trim()||[buy,sell,stock,min].some(x=>!Number.isFinite(x)||x<0))return alert('নাম, দাম ও পরিমাণ সঠিকভাবে দিন');
   p.name=document.getElementById('epName').value.trim();p.barcode=document.getElementById('epBarcode').value.trim();p.unit=document.getElementById('epUnit').value;p.buy=buy;p.sell=sell;p.stock=stock;p.minStock=min;p.category=document.getElementById('epCategory').value.trim()||'সাধারণ';p.expiry=document.getElementById('epExpiry').value;
   closeModal();save();
 };
 window.updateInventorySearch=function(value){
   window.inventorySearchText=value;
   const input=document.getElementById('inventorySearch');
   const pos=input?input.selectionStart:value.length;
   window.renderProducts();
   const next=document.getElementById('inventorySearch');
   if(next){next.focus();try{next.setSelectionRange(pos,pos);}catch(e){}}
 };
 window.renderProducts=function(){
   const el=document.getElementById('productList');if(!el)return;
   const low=db.products.filter(p=>Number(p.stock||0)<=Number(p.minStock??5));
   const soon=db.products.filter(p=>p.expiry&&p.expiry<=new Date(Date.now()+30*86400000).toISOString().slice(0,10));
   let alerts='<div class="panel"><h4>স্টক সতর্কবার্তা ('+low.length+')</h4>'+(low.map(p=>'<div class="transaction">'+esc(p.name)+' — স্টক '+Number(p.stock||0)+' '+esc(p.unit||'পিস')+' <span class="red"> (সতর্কসীমা '+Number(p.minStock??5)+')</span></div>').join('')||'<p class="note">কোনো পণ্যের স্টক সতর্কসীমার নিচে নেই।</p>')+'</div><div class="panel"><h4>মেয়াদ সতর্কবার্তা ('+soon.length+')</h4>'+(soon.map(p=>'<div class="transaction">'+esc(p.name)+' — মেয়াদ: '+esc(p.expiry)+'</div>').join('')||'<p class="note">আগামী ৩০ দিনের মধ্যে মেয়াদ শেষ হবে এমন পণ্য নেই।</p>')+'</div>';
   const cats=[...new Set(db.products.map(p=>p.category||'অন্যান্য'))].sort((a,b)=>a.localeCompare(b,'bn'));
   const selected=window.inventoryCategoryFilter||'সব বিভাগ';
   const filtered=db.products.filter(p=>(selected==='সব বিভাগ'||(p.category||'অন্যান্য')===selected)&&(!window.inventorySearchText||(p.name+' '+(p.barcode||'')).toLowerCase().includes(window.inventorySearchText.toLowerCase())));
   const controls='<div class="panel inventory-tools"><h4>বিভাগ অনুযায়ী পণ্য খুঁজুন</h4><input id="inventorySearch" placeholder="পণ্যের নাম বা বারকোড লিখুন" value="'+esc(window.inventorySearchText||'')+'" oninput="updateInventorySearch(this.value)"><select id="inventoryCategory" onchange="window.inventoryCategoryFilter=this.value;renderProducts()"><option>সব বিভাগ</option>'+cats.map(c=>'<option '+(c===selected?'selected':'')+'>'+esc(c)+'</option>').join('')+'</select><div class="muted">মোট পণ্য: '+db.products.length+' · দেখানো হচ্ছে: '+filtered.length+'</div></div>';
   el.innerHTML=alerts+controls+filtered.map(p=>'<div class="item"><div class="itemtop"><b>'+esc(p.name)+'</b><span class="pill">'+esc(p.category||'অন্যান্য')+'</span></div><div class="muted">একক: '+esc(p.unit||'পিস')+' · বারকোড: '+esc(p.barcode||'নেই')+'</div><div>ক্রয় '+money(p.buy)+' · বিক্রয় '+money(p.sell)+' · স্টক '+Number(p.stock||0)+' · সতর্কসীমা '+Number(p.minStock??5)+'</div>'+(p.expiry?'<div class="muted">মেয়াদ: '+esc(p.expiry)+'</div>':'')+'<div class="actions"><button class="secondary small" onclick="editProduct('+JSON.stringify(p.id)+')">পণ্যের তথ্য/দাম</button><button class="secondary small" onclick="editStock('+JSON.stringify(p.id)+')">স্টক পরিবর্তন</button><button class="danger small" onclick="deleteProduct('+JSON.stringify(p.id)+')">মুছুন</button></div></div>').join('')||'<p class="note">এই বিভাগে কোনো পণ্য নেই।</p>';
 };
 window.render=function(){oldRender();window.renderProducts();};
 window.render();
})();
/* Simplified preset inventory: owner only enters purchase/selling prices. */
(function(){
 const fixedCategories=['সব বিভাগ','চাল-আটা-শস্য','ডাল-ছোলা','তেল-ঘি-চিনি-লবণ','মসলা','নাস্তা-বিস্কুট','নুডলস-সেমাই-পাস্তা','দুধ-চা-কফি','পানীয়','সস-আচার','তাজা বাজার','সাবান-পরিষ্কারক','ব্যক্তিগত পরিচর্যা','টিস্যু-প্লাস্টিক','ঘরোয়া প্রয়োজন','স্টেশনারি','শিশু ও অন্যান্য','অন্যান্য'];
 const icons={'চাল-আটা-শস্য':'🌾','ডাল-ছোলা':'🫘','তেল-ঘি-চিনি-লবণ':'🫙','মসলা':'🌶️','নাস্তা-বিস্কুট':'🍪','নুডলস-সেমাই-পাস্তা':'🍜','দুধ-চা-কফি':'🥛','পানীয়':'🧃','সস-আচার':'🥫','তাজা বাজার':'🥬','সাবান-পরিষ্কারক':'🧼','ব্যক্তিগত পরিচর্যা':'🪥','টিস্যু-প্লাস্টিক':'🧻','ঘরোয়া প্রয়োজন':'🧹','স্টেশনারি':'✏️','শিশু ও অন্যান্য':'🧸','অন্যান্য':'📦'};
 window.savePresetPrice=function(id,field,value){const p=db.products.find(x=>x.id===id);if(!p)return;const n=Number(value);if(value===''||!Number.isFinite(n)||n<0)return; p[field]=n;localStorage.setItem(KEY,JSON.stringify(db));const s=document.getElementById('priceSaved-'+id);if(s){s.textContent='সংরক্ষিত ✓';setTimeout(()=>{if(s)s.textContent=''},1300);}};
 window.renderProducts=function(){
  const el=document.getElementById('productList');if(!el)return;
  const selected=window.inventoryCategoryFilter||'সব বিভাগ';
  const query=(window.inventorySearchText||'').toLowerCase();
  const products=db.products.filter(p=>(selected==='সব বিভাগ'||(p.category||'অন্যান্য')===selected)&&((p.name+' '+(p.barcode||'')).toLowerCase().includes(query)));
  const categoryOptions=fixedCategories.map(c=>'<option value="'+esc(c)+'" '+(c===selected?'selected':'')+'>'+esc(c)+'</option>').join('');
  const controls='<div class="panel inventory-tools"><div style="display:flex;justify-content:space-between;align-items:center;gap:8px"><h4>আপনার দোকানের পণ্যের তালিকা</h4><button type="button" onclick="openProduct()">＋ নতুন পণ্য</button></div><input id="inventorySearch" placeholder="পণ্যের নাম বা বারকোড দিয়ে খুঁজুন" value="'+esc(window.inventorySearchText||'')+'" oninput="updateInventorySearch(this.value)"><select id="inventoryCategory" onchange="window.inventoryCategoryFilter=this.value;renderProducts()">'+categoryOptions+'</select><div class="inventory-count">মোট পণ্য '+db.products.length+'টি · এই তালিকায় '+products.length+'টি</div></div>';
  const cards=products.map(p=>{const cat=p.category||'অন্যান্য',batches=(p.batches||[]).filter(b=>Number(b.remaining)>0).sort((a,b)=>String(a.date||'').localeCompare(String(b.date||''))),tracked=batches.reduce((n,b)=>n+Number(b.remaining||0),0),untracked=Math.max(0,Number(p.stock||0)-tracked),batchRows=batches.map(b=>{const age=Math.max(0,Math.floor((Date.now()-new Date(String(b.date)+'T00:00:00').getTime())/86400000));return '<div class="batch-row"><span>'+esc(b.date||'তারিখ নেই')+' · '+Number(b.remaining||0)+' '+esc(p.unit||'পিস')+'</span><b>'+age+' দিন আগে</b></div>';}).join(''),batchPanel='<div class="batch-panel"><b>মজুতের ক্রয়-তারিখ</b>'+(batchRows||'<div class="muted">'+(Number(p.stock||0)>0?'আগের মজুত: ক্রয়ের তারিখ সংরক্ষিত নেই':'এখনো কেনার ব্যাচ নেই')+'</div>')+(untracked>0&&batchRows?'<div class="muted">তারিখ অজানা পুরোনো মজুত: '+untracked+' '+esc(p.unit||'পিস')+'</div>':'')+'</div>';return '<article class="product-card"><div class="product-card-head"><div class="product-symbol">'+(icons[cat]||'📦')+'</div><div style="min-width:0;flex:1"><div class="product-name">'+esc(p.name)+'</div><div class="muted">'+esc(cat)+' · '+esc(p.unit||'পিস')+(p.barcode?' · '+esc(p.barcode):'')+'</div></div><span class="pill">স্টক '+Number(p.stock||0)+'</span></div><div class="price-grid"><div class="price-box"><label>ক্রয়মূল্য (৳)</label><input aria-label="'+esc(p.name)+' ক্রয়মূল্য" type="number" min="0" step="any" value="'+Number(p.buy||0)+'" onchange="savePresetPrice('+JSON.stringify(p.id)+',\'buy\',this.value)"></div><div class="price-box"><label>বিক্রয়মূল্য (৳)</label><input aria-label="'+esc(p.name)+' বিক্রয়মূল্য" type="number" min="0" step="any" value="'+Number(p.sell||0)+'" onchange="savePresetPrice('+JSON.stringify(p.id)+',\'sell\',this.value)"></div></div>'+batchPanel+'<div class="product-foot"><span>একক: '+esc(p.unit||'পিস')+'</span><span class="price-saved" id="priceSaved-'+esc(p.id)+'"></span></div></article>';}).join('');
  el.innerHTML=controls+'<div class="product-grid">'+(cards||'<p class="note">এই বিভাগে কোনো পণ্য পাওয়া যায়নি।</p>')+'</div>';
 };
 const style=document.createElement('style');style.textContent='#products .panel:first-child .note{margin:8px 0 0}.batch-panel{margin-top:10px;padding:10px 11px;border-radius:12px;background:#f5f9f6;border:1px solid #e7efe9;font-size:12px}.batch-panel>b{display:block;margin-bottom:6px;color:#285c40}.batch-row{display:flex;justify-content:space-between;gap:8px;padding:4px 0;border-top:1px solid #e5eee7}.batch-row b{color:#176b48;white-space:nowrap}';document.head.appendChild(style);
 window.renderProducts();
})();
