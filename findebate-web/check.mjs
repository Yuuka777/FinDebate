import { chromium } from 'playwright-core'
const browser = await chromium.launch({ executablePath: 'C:/Program Files/Google/Chrome/Application/chrome.exe', headless: true })
const page = await browser.newPage({ viewport: { width: 1440, height: 900 } })
const errors = []
page.on('pageerror', (e) => errors.push(e.message))
await page.goto('http://localhost:5173/', { waitUntil: 'networkidle' })
await page.waitForTimeout(900)
const overflow = await page.locator('.side-foot').evaluate((el) => ({
  client: el.clientWidth, scroll: el.scrollWidth, sideClient: el.parentElement.clientWidth
}))
await page.locator('.side-foot').screenshot({ path: 'shot-side.png' })
await page.locator('.usage-entry').click()
await page.waitForTimeout(1600)
await page.screenshot({ path: 'shot-dialog.png' })
const dlg = await page.locator('.usage-dialog').boundingBox()
const inner = await page.locator('.usage-dialog .el-dialog__body').evaluate((el) => ({
  client: el.clientWidth, scroll: el.scrollWidth
}))
console.log(JSON.stringify({ overflow, dlg: { w: Math.round(dlg.width) }, inner, errors }))
await browser.close()
