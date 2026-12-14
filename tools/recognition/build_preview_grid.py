"""Build the Android color descriptors, not distributable full-resolution textures."""
import struct

from preview_corpus import CAT, DATA, artworks, cv2, decode, np


def descriptor(image, background):
    alpha = image[:, :, 3:] / 255
    composite = image[:, :, :3]*alpha + np.array(background)*(1-alpha)
    return cv2.resize(composite[4:-4, 4:-4], (16, 16), interpolation=cv2.INTER_AREA).round().astype('uint8')


if __name__ == '__main__':
    entries = artworks()
    target = DATA.parents[1] / 'android-app/app/src/main/assets/preview-grid.bin'
    with target.open('wb') as out:
        out.write(b'GRID0001' + struct.pack('>I', len(entries)))
        for key, (name, _, path) in entries.items():
            for field in ('canonicalId', 'showdownId', 'displayName'):
                raw = CAT[name][field].encode('utf8')
                out.write(struct.pack('>H', len(raw)) + raw)
            out.write(bytes([key.endswith('*')]))
            for background in [(191, 65, 77), (50, 7, 122)]:
                out.write(descriptor(decode(path), background).tobytes())
    print(target, target.stat().st_size)
