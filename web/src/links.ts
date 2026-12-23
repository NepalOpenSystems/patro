import invite from "../../core/invite.json" with { type: "json" };

/** Where an invited friend lands, and the QR code of that address. Both change in core/invite.json. */
export const INVITE: string = invite.link;
export const INVITE_CODE: { readonly size: number; readonly path: string } = invite.code;

export const REPOSITORY = "https://github.com/NepalOpenSystems/patro";
