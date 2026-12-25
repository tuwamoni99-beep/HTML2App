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
 if(!db.products.length){
   db.products=catalog.map((x,i)=>({id:'starter-'+(i+1),name:x[0],barcode:'',unit:x[1],buy:0,sell:0,stock:0,minStock:5,expiry:'',category:'সাধারণ'}));
   localStorage.setItem(KEY,JSON.stringify(db));
 }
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
 window.renderProducts=function(){
   const el=document.getElementById('productList');if(!el)return;
   const low=db.products.filter(p=>Number(p.stock||0)<=Number(p.minStock??5));
   const soon=db.products.filter(p=>p.expiry&&p.expiry<=new Date(Date.now()+30*86400000).toISOString().slice(0,10));
   let alerts='<div class="panel"><h4>স্টক সতর্কবার্তা ('+low.length+')</h4>'+(low.map(p=>'<div class="transaction">'+esc(p.name)+' — স্টক '+Number(p.stock||0)+' '+esc(p.unit||'পিস')+' <span class="red"> (সতর্কসীমা '+Number(p.minStock??5)+')</span></div>').join('')||'<p class="note">কোনো পণ্যের স্টক সতর্কসীমার নিচে নেই।</p>')+'</div><div class="panel"><h4>মেয়াদ সতর্কবার্তা ('+soon.length+')</h4>'+(soon.map(p=>'<div class="transaction">'+esc(p.name)+' — মেয়াদ: '+esc(p.expiry)+'</div>').join('')||'<p class="note">আগামী ৩০ দিনের মধ্যে মেয়াদ শেষ হবে এমন পণ্য নেই।</p>')+'</div>';
   el.innerHTML=alerts+db.products.map(p=>'<div class="item"><b>'+esc(p.name)+'</b> <span class="pill">'+esc(p.category||'সাধারণ')+'</span><div class="muted">একক: '+esc(p.unit||'পিস')+' · বারকোড: '+esc(p.barcode||'নেই')+'</div><div>ক্রয় '+money(p.buy)+' · বিক্রয় '+money(p.sell)+' · স্টক '+Number(p.stock||0)+' · সতর্কসীমা '+Number(p.minStock??5)+'</div>'+(p.expiry?'<div class="muted">মেয়াদ: '+esc(p.expiry)+'</div>':'')+'<div class="actions"><button class="secondary small" onclick="editProduct('+JSON.stringify(p.id)+')">পণ্যের তথ্য/দাম</button><button class="secondary small" onclick="editStock('+JSON.stringify(p.id)+')">স্টক পরিবর্তন</button><button class="danger small" onclick="deleteProduct('+JSON.stringify(p.id)+')">মুছুন</button></div></div>').join('')||'<p class="note">এখনো পণ্য যোগ করা হয়নি।</p>';
 };
 window.render=function(){oldRender();window.renderProducts();};
 window.render();
})();