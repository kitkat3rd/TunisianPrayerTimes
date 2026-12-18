import publicKeyPem from "../../config/islamic-dates-public.pem";
import {runMonitor} from "./index.js";

export default {
  async scheduled(controller, env) {
    const result = await runMonitor(env, {now: new Date(controller.scheduledTime), publicKeyPem});
    console.log(JSON.stringify(result));
  },
};
