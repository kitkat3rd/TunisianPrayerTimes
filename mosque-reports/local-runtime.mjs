import { DatabaseSync } from 'node:sqlite';
import fs from 'node:fs';
import path from 'node:path';
const loadFile = (name) =>
  fs.readFileSync(new URL(name, import.meta.url), 'utf8');
const moduleUrl = (text) =>
  'data:text/javascript;base64,' + Buffer.from(text).toString('base64');
const validationUrl = moduleUrl(loadFile('./validation.mjs'));
const alertsUrl = moduleUrl(
  loadFile('./alerts.mjs').replace(
    "'./validation.mjs'",
    JSON.stringify(validationUrl),
  ),
);
const code = loadFile('./worker.mjs')
  .replace("import publicMosqueList from './public-mosques.txt';", () => {
    const catalogue = JSON.parse(loadFile('../android-app/app/src/main/assets/mosques/tunisia-mosques.geojson'));
    // The same lines as deploy.py writes: the identifier, then a tab and the public name.
    const line = (f) => {
      const name = String(f.properties?.nameAr || f.properties?.name || '').split(/\s+/).filter(Boolean).join(' ');
      return name ? f.id + '\t' + name : f.id;
    };
    return 'const publicMosqueList=' + JSON.stringify(catalogue.features.map(line).join('\n')) + ';';
  })
  .replace("import dashboardStyle from './dashboard.css';", () => 'const dashboardStyle='+JSON.stringify(loadFile('./dashboard.css'))+';')
  .replace("import googleSatellite from './google-satellite.html';", () => 'const googleSatellite='+JSON.stringify(loadFile('./google-satellite.html'))+';')
  .replace("import privacy from './privacy.html';", 'const privacy='+JSON.stringify(loadFile('./privacy.html'))+';')
  .replace("'./alerts.mjs'", JSON.stringify(alertsUrl))
  .replace(
    "'./validation.mjs'",
    JSON.stringify(moduleUrl(loadFile('./validation.mjs'))),
  )
  .replace(
    "import dashboard from './dashboard.html';",
    () => 'const dashboard=' + JSON.stringify(loadFile('./dashboard.html')) + ';',
  );
const { default: worker, ReportLedger } = await import(moduleUrl(code));
export {worker};
export function environment(reviewKey, directory) {
  const instances = new Map();
  const databases = [];
  return {
    close() {
      for (const db of databases.splice(0)) db.close();
      instances.clear();
    },
    REVIEW_KEY: reviewKey,
    LEDGER: {
      idFromName: (x) => x,
      get(name) {
        if (!instances.has(name)) {
          const db = new DatabaseSync(directory ? path.join(directory,name+'.sqlite') : ':memory:');
          databases.push(db);
          let alarm = null;
          const sql = {
            exec(statement, ...args) {
              if (!args.length && statement.includes(';')) {
                db.exec(statement);
                return;
              }
              const rows = db.prepare(statement).all(...args);
              return { toArray: () => rows, one: () => rows[0] };
            },
          };
          instances.set(
            name,
            new ReportLedger(
              {
                storage: {
                  sql,
                  getAlarm: async () => alarm,
                  setAlarm: async (n) => {
                    alarm = n;
                  },
                  transactionSync: (fn) => {
                    db.exec('BEGIN');
                    try {
                      fn();
                      db.exec('COMMIT');
                    } catch (e) {
                      db.exec('ROLLBACK');
                      throw e;
                    }
                  },
                },
              },
              {},
            ),
          );
        }
        return instances.get(name);
      },
    },
  };
}
