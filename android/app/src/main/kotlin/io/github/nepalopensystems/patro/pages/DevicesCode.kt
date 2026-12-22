package io.github.nepalopensystems.patro.pages

/** Modules along one side of the code. */
internal const val QR_SIZE = 29

/**
 * The QR code of Patro's repository on GitHub, as rectangles of SVG path data. It is fixed, so no encoder is needed;
 * a test reads it back and checks the address.
 */
internal const val QR_PATH: String =
    "M0 0h7v1h-7zM9 0h1v1h-1zM11 0h1v1h-1zM13 0h1v1h-1zM17 0h2v1h-2zM22 0h7v1h-7zM0 1h1v1h-1zM6 1h1v1h-1z" +
        "M8 1h3v1h-3zM12 1h1v1h-1zM16 1h1v1h-1zM18 1h1v1h-1zM22 1h1v1h-1zM28 1h1v1h-1zM0 2h1v1h-1zM2 2h3v1h-3z" +
        "M6 2h1v1h-1zM8 2h1v1h-1zM10 2h1v1h-1zM16 2h1v1h-1zM22 2h1v1h-1zM24 2h3v1h-3zM28 2h1v1h-1zM0 3h1v1h-1z" +
        "M2 3h3v1h-3zM6 3h1v1h-1zM8 3h1v1h-1zM11 3h3v1h-3zM15 3h3v1h-3zM22 3h1v1h-1zM24 3h3v1h-3zM28 3h1v1h-1z" +
        "M0 4h1v1h-1zM2 4h3v1h-3zM6 4h1v1h-1zM10 4h1v1h-1zM17 4h4v1h-4zM22 4h1v1h-1zM24 4h3v1h-3zM28 4h1v1h-1z" +
        "M0 5h1v1h-1zM6 5h1v1h-1zM10 5h2v1h-2zM16 5h1v1h-1zM20 5h1v1h-1zM22 5h1v1h-1zM28 5h1v1h-1zM0 6h7v1h-7z" +
        "M8 6h1v1h-1zM10 6h1v1h-1zM12 6h1v1h-1zM14 6h1v1h-1zM16 6h1v1h-1zM18 6h1v1h-1zM20 6h1v1h-1zM22 6h7v1h-7z" +
        "M8 7h2v1h-2zM14 7h2v1h-2zM18 7h1v1h-1zM20 7h1v1h-1zM0 8h1v1h-1zM6 8h1v1h-1zM8 8h2v1h-2zM12 8h5v1h-5z" +
        "M21 8h2v1h-2zM25 8h3v1h-3zM1 9h2v1h-2zM5 9h1v1h-1zM8 9h4v1h-4zM15 9h1v1h-1zM17 9h3v1h-3zM21 9h1v1h-1z" +
        "M23 9h2v1h-2zM26 9h2v1h-2zM0 10h1v1h-1zM3 10h5v1h-5zM10 10h3v1h-3zM14 10h4v1h-4zM24 10h1v1h-1z" +
        "M0 11h2v1h-2zM3 11h1v1h-1zM7 11h1v1h-1zM9 11h1v1h-1zM11 11h2v1h-2zM16 11h1v1h-1zM19 11h3v1h-3z" +
        "M25 11h1v1h-1zM1 12h1v1h-1zM4 12h7v1h-7zM16 12h1v1h-1zM20 12h1v1h-1zM22 12h2v1h-2zM28 12h1v1h-1z" +
        "M0 13h5v1h-5zM9 13h1v1h-1zM14 13h3v1h-3zM20 13h1v1h-1zM22 13h3v1h-3zM27 13h2v1h-2zM2 14h1v1h-1z" +
        "M6 14h4v1h-4zM11 14h3v1h-3zM15 14h2v1h-2zM18 14h1v1h-1zM20 14h2v1h-2zM24 14h3v1h-3zM4 15h1v1h-1z" +
        "M7 15h1v1h-1zM12 15h1v1h-1zM14 15h1v1h-1zM18 15h2v1h-2zM23 15h2v1h-2zM26 15h1v1h-1zM28 15h1v1h-1z" +
        "M0 16h7v1h-7zM11 16h5v1h-5zM17 16h1v1h-1zM19 16h1v1h-1zM21 16h1v1h-1zM23 16h1v1h-1zM25 16h2v1h-2z" +
        "M0 17h1v1h-1zM2 17h1v1h-1zM9 17h1v1h-1zM13 17h1v1h-1zM15 17h2v1h-2zM18 17h2v1h-2zM22 17h3v1h-3z" +
        "M26 17h3v1h-3zM0 18h3v1h-3zM4 18h1v1h-1zM6 18h1v1h-1zM8 18h1v1h-1zM15 18h3v1h-3zM19 18h1v1h-1z" +
        "M24 18h2v1h-2zM28 18h1v1h-1zM0 19h1v1h-1zM2 19h4v1h-4zM7 19h1v1h-1zM12 19h1v1h-1zM14 19h1v1h-1z" +
        "M16 19h1v1h-1zM20 19h1v1h-1zM22 19h1v1h-1zM0 20h1v1h-1zM2 20h1v1h-1zM6 20h1v1h-1zM8 20h5v1h-5z" +
        "M15 20h3v1h-3zM19 20h6v1h-6zM26 20h3v1h-3zM8 21h1v1h-1zM14 21h2v1h-2zM17 21h2v1h-2zM20 21h1v1h-1z" +
        "M24 21h2v1h-2zM0 22h7v1h-7zM10 22h2v1h-2zM15 22h3v1h-3zM19 22h2v1h-2zM22 22h1v1h-1zM24 22h3v1h-3z" +
        "M0 23h1v1h-1zM6 23h1v1h-1zM9 23h3v1h-3zM15 23h1v1h-1zM18 23h3v1h-3zM24 23h1v1h-1zM27 23h1v1h-1z" +
        "M0 24h1v1h-1zM2 24h3v1h-3zM6 24h1v1h-1zM12 24h4v1h-4zM17 24h1v1h-1zM19 24h7v1h-7zM27 24h1v1h-1z" +
        "M0 25h1v1h-1zM2 25h3v1h-3zM6 25h1v1h-1zM10 25h2v1h-2zM15 25h2v1h-2zM19 25h3v1h-3zM25 25h2v1h-2z" +
        "M28 25h1v1h-1zM0 26h1v1h-1zM2 26h3v1h-3zM6 26h1v1h-1zM10 26h1v1h-1zM12 26h16v1h-16zM0 27h1v1h-1z" +
        "M6 27h1v1h-1zM9 27h2v1h-2zM16 27h1v1h-1zM22 27h2v1h-2zM25 27h2v1h-2zM28 27h1v1h-1zM0 28h7v1h-7z" +
        "M8 28h2v1h-2zM12 28h2v1h-2zM16 28h2v1h-2zM19 28h1v1h-1zM22 28h3v1h-3zM26 28h1v1h-1z"
