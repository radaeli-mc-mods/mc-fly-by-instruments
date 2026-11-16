# Redstone output polarity

Approved implementation plan for the Radar Altimeter, Terrain Scanner, and Advanced Terrain Scanner.

- Store an inversion flag per active output channel. This gives the Advanced scanner independent polarity for Front, Left, and Right.
- Keep each channel's distance thresholds and show them in signal order: Signal 0, then Signal 15. A polarity choice swaps which threshold each row represents; the other row changes with it.
- Persist the flag with the block configuration and carry it through the sensor screen payload. Existing saves without the flag retain normal polarity.
- Apply inversion to valid measurements before sending the output to block faces or Create Redstone Link. Unavailable/failed readings remain 0; a valid terrain scan with no contact follows the configured far endpoint.
- Update English and Brazilian Portuguese UI text and player guides.

The normal mappings remain Radar Altimeter low = 0 / high = 15 and terrain near = 15 / far = 0.
