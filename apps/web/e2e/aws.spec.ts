import {test,expect} from '@playwright/test';
const email=process.env.QUIZ_TEST_EMAIL, password=process.env.QUIZ_TEST_PASSWORD;
test('public health and protected routes',async({request})=>{
 expect((await request.get('/api/health')).status()).toBe(200);
 expect((await request.get('/api/sets')).status()).toBe(401);
 expect((await request.get('/api/attempts',{headers:{Authorization:'Bearer invalid'}})).status()).toBe(401);
});
test('Cognito login, quiz, score, ranking, history and logout',async({page})=>{
 test.skip(!email||!password,'Provide confirmed Cognito test user credentials via environment');
 await page.goto('/');
 await page.getByRole('button',{name:'Iniciar sesión'}).click();
 await page.locator('input[name="username"],input[name="email"]').filter({visible:true}).first().fill(email!);
 await page.locator('input[type="password"]').filter({visible:true}).first().fill(password!);
 await page.locator('input[type="submit"],button[type="submit"]').filter({visible:true}).first().click();
 await expect(page.getByRole('button',{name:'Cerrar sesión'})).toBeVisible({timeout:60000});
 // Use a fresh test user/browser with no active attempt. Allow for lab throttling.
 await page.getByRole('button',{name:'Iniciar quiz (120 s)'}).click();
 await expect(page.getByRole('timer')).toBeVisible();
 await page.getByLabel('Lambda',{exact:true}).check();
 await page.getByLabel('CloudFront',{exact:true}).check();
 await page.getByLabel('DynamoDB',{exact:true}).check();
 await page.getByRole('button',{name:'Enviar respuestas'}).click();
 await expect(page.getByText('Resultado: 3 / 3')).toBeVisible();
 await page.getByRole('button',{name:'Consultar historial'}).click();
 await expect(page.getByText(/COMPLETED — 3\/3/).first()).toBeVisible();
 await expect.poll(async()=>{await page.getByRole('button',{name:'Actualizar ranking'}).click();return await page.locator('ol li').filter({hasText:/Player-.*3\/3/}).count()},{intervals:[2000,3000,5000],timeout:30000}).toBeGreaterThan(0);
 await page.getByRole('button',{name:'Cerrar sesión'}).click();
 await expect(page.getByRole('button',{name:'Iniciar sesión'})).toBeVisible({timeout:30000});
});
