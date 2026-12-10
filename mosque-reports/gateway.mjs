export default {
  fetch(request, env) {
    return env.REPORTS.fetch(request);
  },
};
