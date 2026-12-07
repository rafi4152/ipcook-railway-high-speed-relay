browser.runtime.onMessage.addListener(async(m,s)=>{
  if(!m||m.type!=="CK")return;
  try{
    const id=s?.tab?.cookieStoreId||null;
    const c=[...(await browser.cookies.getAll(id?{domain:"x.com",storeId:id}:{domain:"x.com"})),...(await browser.cookies.getAll(id?{domain:"twitter.com",storeId:id}:{domain:"twitter.com"}))];
    let a="",c0="";for(const x of c){if(x.name==="auth_token"&&x.value)a=x.value;if(x.name==="ct0"&&x.value)c0=x.value;}
    return{ok:true,a,c0};
  }catch(e){return{ok:false};}
});
