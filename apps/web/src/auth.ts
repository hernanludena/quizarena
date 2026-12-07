import { UserManager, WebStorageStateStore, type User } from 'oidc-client-ts';
type Config={issuer:string;clientId:string;loginUrl:string};
export async function initAuth(){
 const response=await fetch('/auth-config.json',{cache:'no-store'});
 if(!response.ok)throw new Error('Configuración de Cognito no publicada');
 const c=await response.json() as Config;
 const redirect=window.location.origin+'/';
 const manager=new UserManager({authority:c.issuer,client_id:c.clientId,redirect_uri:redirect,
   response_type:'code',scope:'openid quizarena/play',automaticSilentRenew:false,
   loadUserInfo:false,userStore:new WebStorageStateStore({store:window.sessionStorage}),
   stateStore:new WebStorageStateStore({store:window.sessionStorage}),
   metadata:{issuer:c.issuer,authorization_endpoint:c.loginUrl+'/oauth2/authorize',
     token_endpoint:c.loginUrl+'/oauth2/token',jwks_uri:c.issuer+'/.well-known/jwks.json'}});
 const params=new URLSearchParams(window.location.search);
 let user:User|null;
 if(params.has('code')||params.has('error')){try{user=await manager.signinRedirectCallback()}finally{window.history.replaceState({},'',redirect)}}
 else user=await manager.getUser();
 if(user?.expired) { await manager.removeUser(); user=null; }
 return {user,manager,logout:async()=>{await manager.removeUser();const u=new URL(c.loginUrl+'/logout');u.searchParams.set('client_id',c.clientId);u.searchParams.set('logout_uri',redirect);window.location.assign(u.toString())}};
}
