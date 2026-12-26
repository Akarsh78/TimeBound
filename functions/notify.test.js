const test = require("node:test");
const assert = require("node:assert");
const { notificationsFor } = require("./notify");
const r = (status, extra = {}) => ({ status, bookingRef: "TB-1", origin: "Noida", destination: "Agra", customerUid: "c", driverUid: "d", ...extra });

test("new request goes to staff", () => {
  const [n] = notificationsFor(null, r("REQUESTED"));
  assert.ok(n.roles.includes("SUPPLY_TEAM"));
});
test("assignment goes only to the driver", () => {
  const n = notificationsFor(r("CONFIRMED"), r("ASSIGNED"));
  assert.deepStrictEqual(n.map((x) => x.uid), ["d"]);
});
test("quote goes to the customer", () => assert.strictEqual(notificationsFor(r("REQUESTED"), r("QUOTED"))[0].uid, "c"));
test("no status change sends nothing", () => assert.deepStrictEqual(notificationsFor(r("QUOTED"), r("QUOTED")), []));
test("decline asks staff to reassign", () => assert.match(notificationsFor(r("ASSIGNED"), r("CONFIRMED"))[0].title, /declined/));
