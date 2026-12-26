// Decides who is told about a status change. Pure, so it can be tested without Firebase.
const APPROVERS = ["OWNER", "SUPER_ADMIN", "ADMIN"];
const STAFF = [...APPROVERS, "SUPPLY_TEAM", "OPERATIONS"];

function notificationsFor(before, after) {
  if (!after || (before && before.status === after.status)) return [];
  const route = `${after.bookingRef}: ${after.origin} to ${after.destination}`;
  const customer = (title) => ({ uid: after.customerUid, title, body: route });
  const roles = (list, title) => ({ roles: list, title, body: route });
  switch (after.status) {
    case "REQUESTED": return [roles(STAFF, before ? "Customer asked for a new price" : "New booking request")];
    case "PRICE_PROPOSED": return [roles(APPROVERS, "Price waiting for approval")];
    case "QUOTED": return [customer("Your price is ready")];
    case "CONFIRMED":
      return [roles(STAFF, before && before.status === "ASSIGNED" ? "Driver declined, assign another" : "Customer accepted, assign a driver")];
    case "ASSIGNED": return [{ uid: after.driverUid, title: "New trip assigned to you", body: route }];
    case "ACCEPTED": return [customer("Driver accepted your trip"), roles(STAFF, "Driver accepted")];
    case "PICKUP": return [customer("Driver is at pickup")];
    case "IN_TRANSIT": return [customer("Your load is in transit")];
    case "DELIVERED": return [customer("Your load was delivered"), roles(STAFF, "Trip delivered")];
    case "CANCELLED": return [roles(STAFF, "Booking cancelled")];
    default: return [];
  }
}

module.exports = { notificationsFor, STAFF };
