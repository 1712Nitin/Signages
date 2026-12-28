import test from 'node:test';
import assert from 'node:assert/strict';
import {
  buildAlbumSummaries,
  buildMemberSummaries,
  buildShareableFolderUrl,
  dedupeConnectedFolders,
  extractAvailableYears,
  filterAndSortMedia,
  formatFileSize,
  formatVideoDuration,
  getFileTypeLabel,
  getMemberInitials,
  normalizeDriveFile,
  parseDriveFolderId,
  parseDriveFolderRef,
  parseExifTimestamp,
  parseFolderIdsFromSearch,
  resizeDriveThumbnailUrl,
  resolveHierarchyContext,
} from './galleryLogic';
import { DEFAULT_FILTERS, type DriveFileRaw, type MediaItem } from '../types/gallery';

test('parseDriveFolderId extracts IDs from common URL formats and bare IDs', () => {
  assert.equal(
    parseDriveFolderId('https://drive.google.com/drive/folders/1AbCdEfGhIjKlMnOpQrSt?usp=sharing'),
    '1AbCdEfGhIjKlMnOpQrSt',
  );
  assert.equal(
    parseDriveFolderId('https://drive.google.com/drive/u/0/folders/1ZyXwVuTsRqPoNmLkJiHg'),
    '1ZyXwVuTsRqPoNmLkJiHg',
  );
  assert.equal(
    parseDriveFolderId('https://drive.google.com/open?id=1OpenLinkFolderId12345'),
    '1OpenLinkFolderId12345',
  );
  assert.equal(parseDriveFolderId('1RawFolderIdExample9876'), '1RawFolderIdExample9876');
  assert.equal(parseDriveFolderId('https://example.com/folders/1AbCdEfGhIjKlMnOp'), null);
  assert.equal(parseDriveFolderId('short'), null);
  assert.equal(parseDriveFolderId('   '), null);
  assert.deepEqual(
    parseDriveFolderRef(
      'https://drive.google.com/drive/folders/1AbCdEfGhIjKlMnOpQrSt?resourcekey=0-XYZ123&usp=sharing',
    ),
    { id: '1AbCdEfGhIjKlMnOpQrSt', resourceKey: '0-XYZ123' },
  );
});

test('parseFolderIdsFromSearch and buildShareableFolderUrl round-trip deduplicated IDs', () => {
  const url = buildShareableFolderUrl('https://kinsfolk.app', '/', [
    '1FolderAlpha12345',
    '1FolderBeta67890',
    '1FolderAlpha12345',
  ]);
  assert.equal(url, 'https://kinsfolk.app/?folder=1FolderAlpha12345%2C1FolderBeta67890');
  const parsed = parseFolderIdsFromSearch('?folder=1FolderAlpha12345,1FolderBeta67890&folders=1FolderBeta67890');
  assert.deepEqual(parsed, ['1FolderAlpha12345', '1FolderBeta67890']);
});

test('resizeDriveThumbnailUrl replaces size suffix safely', () => {
  assert.equal(
    resizeDriveThumbnailUrl('https://lh3.googleusercontent.com/abc=s220', 640),
    'https://lh3.googleusercontent.com/abc=s640',
  );
  assert.equal(
    resizeDriveThumbnailUrl('https://lh3.googleusercontent.com/abc=w400-h300', 1600),
    'https://lh3.googleusercontent.com/abc=s1600',
  );
  assert.equal(resizeDriveThumbnailUrl(undefined, 640), null);
});

test('resolveHierarchyContext supports flat, album-only, and member/album trees', () => {
  assert.deepEqual(resolveHierarchyContext([], 'Asha Sharma', 'Family Archive'), {
    memberName: 'Asha Sharma',
    albumName: 'Family Archive',
  });
  assert.deepEqual(resolveHierarchyContext(['Goa 2026'], 'Asha Sharma', 'Family Archive'), {
    memberName: 'Asha Sharma',
    albumName: 'Goa 2026',
  });
  assert.deepEqual(resolveHierarchyContext(['Dad', 'Diwali 2026'], 'Asha Sharma', 'Family Archive'), {
    memberName: 'Dad',
    albumName: 'Diwali 2026',
  });
  assert.deepEqual(
    resolveHierarchyContext(['Sister', 'Wedding', 'Sangeet'], 'Asha Sharma', 'Family Archive'),
    {
      memberName: 'Sister',
      albumName: 'Wedding / Sangeet',
    },
  );
});

test('normalizeDriveFile classifies photos, videos, docs, audio, and other files while skipping folders', () => {
  const folder: DriveFileRaw = {
    id: 'f1',
    name: 'Album',
    mimeType: 'application/vnd.google-apps.folder',
  };
  assert.equal(
    normalizeDriveFile(folder, {
      rootFolderId: 'r1',
      rootFolderLabel: 'Root',
      albumId: 'a1',
      relativeFolderNames: [],
    }),
    null,
  );

  const doc = normalizeDriveFile(
    { id: 'doc1', name: 'notes.pdf', mimeType: 'application/pdf' },
    { rootFolderId: 'r1', rootFolderLabel: 'Notes', albumId: 'a1', relativeFolderNames: [] },
  );
  assert.equal(doc?.kind, 'document');
  assert.equal(doc?.fileTypeLabel, 'PDF');

  const gdoc = normalizeDriveFile(
    { id: 'gd1', name: 'Study Guide', mimeType: 'application/vnd.google-apps.document' },
    { rootFolderId: 'r1', rootFolderLabel: 'Notes', albumId: 'a1', relativeFolderNames: [] },
  );
  assert.equal(gdoc?.kind, 'document');
  assert.equal(gdoc?.fileTypeLabel, 'Doc');

  const audio = normalizeDriveFile(
    { id: 'au1', name: 'song.mp3', mimeType: 'audio/mpeg' },
    { rootFolderId: 'r1', rootFolderLabel: 'Music', albumId: 'a1', relativeFolderNames: [] },
  );
  assert.equal(audio?.kind, 'audio');
  assert.equal(audio?.fileTypeLabel, 'MP3');

  const zip = normalizeDriveFile(
    { id: 'z1', name: 'backup.zip', mimeType: 'application/zip' },
    { rootFolderId: 'r1', rootFolderLabel: 'Files', albumId: 'a1', relativeFolderNames: [] },
  );
  assert.equal(zip?.kind, 'other');
  assert.equal(zip?.fileTypeLabel, 'Archive');

  const octetPhoto = normalizeDriveFile(
    { id: 'oct1', name: 'family_trip.HEIC', mimeType: 'application/octet-stream' },
    { rootFolderId: 'r1', rootFolderLabel: 'Family', albumId: 'a1', relativeFolderNames: [] },
  );
  assert.equal(octetPhoto?.kind, 'photo');
  assert.equal(getFileTypeLabel('application/octet-stream', 'family_trip.HEIC', 'photo'), 'HEIC');

  const photo: DriveFileRaw = {
    id: 'img1',
    name: 'IMG_1024.jpg',
    mimeType: 'image/jpeg',
    createdTime: '2026-11-15T10:00:00.000Z',
    size: '4194304',
    owners: [{ displayName: 'Rohan Patel', emailAddress: 'rohan@example.com' }],
    imageMediaMetadata: {
      width: 4000,
      height: 3000,
      time: '2026:11:14 19:45:10',
      cameraMake: 'Google',
      cameraModel: 'Pixel 9',
      focalLength: 24,
      aperture: 1.7,
      exposureTime: 0.005,
      isoSpeed: 200,
    },
  };

  const normalized = normalizeDriveFile(photo, {
    rootFolderId: 'root1',
    rootFolderLabel: 'Family Archive',
    albumId: 'alb-diwali',
    relativeFolderNames: ['Mom', 'Diwali 2026'],
  });
  assert.ok(normalized);
  assert.equal(normalized.kind, 'photo');
  assert.equal(normalized.memberName, 'Mom');
  assert.equal(normalized.albumName, 'Diwali 2026');
  assert.equal(normalized.cameraLabel, 'Google Pixel 9');
  assert.equal(normalized.exifSummary, '24mm · f/1.7 · 1/200s · ISO 200');
  assert.equal(parseExifTimestamp('2026:11:14 19:45:10')?.slice(0, 10), '2026-11-14');
});

test('filterAndSortMedia filters all, media, document, audio, member, and query accurately', () => {
  const sample: MediaItem[] = [
    {
      id: '1',
      name: 'diwali_lights.jpg',
      mimeType: 'image/jpeg',
      kind: 'photo',
      fileTypeLabel: 'JPG',
      createdAt: '2026-11-14T18:00:00.000Z',
      capturedAt: '2026-11-14T18:00:00.000Z',
      memberName: 'Mom',
      albumId: 'alb1',
      albumName: 'Diwali 2026',
      rootFolderId: 'r1',
      rootFolderLabel: 'Family',
      thumbnailLink: 'https://example.com/t1=s220',
    },
    {
      id: '2',
      name: 'beach_sunset.mp4',
      mimeType: 'video/mp4',
      kind: 'video',
      fileTypeLabel: 'MP4',
      createdAt: '2025-05-02T17:00:00.000Z',
      capturedAt: '2025-05-02T17:00:00.000Z',
      memberName: 'Dad',
      albumId: 'alb2',
      albumName: 'Goa Trip',
      rootFolderId: 'r1',
      rootFolderLabel: 'Family',
    },
    {
      id: '3',
      name: 'study_notes.pdf',
      mimeType: 'application/pdf',
      kind: 'document',
      fileTypeLabel: 'PDF',
      createdAt: '2026-11-14T21:00:00.000Z',
      capturedAt: '2026-11-14T21:00:00.000Z',
      memberName: 'Nitin',
      albumId: 'alb3',
      albumName: 'Study Material',
      rootFolderId: 'r1',
      rootFolderLabel: 'Family',
    },
  ];

  assert.equal(filterAndSortMedia(sample, DEFAULT_FILTERS).length, 3);
  assert.deepEqual(
    filterAndSortMedia(sample, { ...DEFAULT_FILTERS, mediaType: 'media' }).map((i) => i.id),
    ['1', '2'],
  );
  assert.deepEqual(
    filterAndSortMedia(sample, { ...DEFAULT_FILTERS, mediaType: 'document' }).map((i) => i.id),
    ['3'],
  );
  assert.deepEqual(
    filterAndSortMedia(sample, { ...DEFAULT_FILTERS, query: 'pdf' }).map((i) => i.id),
    ['3'],
  );
  assert.deepEqual(extractAvailableYears(sample), ['2026', '2025']);

  const albums = buildAlbumSummaries(sample);
  assert.equal(albums.length, 3);
  assert.equal(albums[0].name, 'Study Material');
  assert.equal(albums[0].otherCount, 1);

  const members = buildMemberSummaries(sample);
  assert.equal(members.length, 3);
});

test('formatting helpers and folder deduplication behave accurately', () => {
  assert.equal(formatFileSize(1536), '2 KB');
  assert.equal(formatFileSize(5 * 1024 * 1024), '5.0 MB');
  assert.equal(formatVideoDuration(125000), '2:05');
  assert.equal(formatVideoDuration(0), null);
  assert.equal(getMemberInitials('Priya Verma'), 'PV');
  assert.equal(getMemberInitials('Mom'), 'MO');
  const deduped = dedupeConnectedFolders([
    { id: '111111111111', label: 'Primary', addedAt: '2026-01-01' },
    { id: '111111111111', label: 'Duplicate', addedAt: '2026-01-02', resourceKey: '0-KEY' },
  ]);
  assert.equal(deduped.length, 1);
  assert.equal(deduped[0].resourceKey, '0-KEY');
});
