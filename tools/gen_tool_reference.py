#!/usr/bin/env python3
"""Regenerate docs/TOOLS.md from a running Lensbridge (GET /api/ lists every tool with its schema).
Usage: python3 tools/gen_tool_reference.py <token> [port]"""
import json, sys, urllib.request
token = sys.argv[1]; port = sys.argv[2] if len(sys.argv) > 2 else '25599'
req = urllib.request.Request(f'http://127.0.0.1:{port}/api/', headers={'Authorization': 'Bearer ' + token})
tools = json.load(urllib.request.urlopen(req))
GROUPS = [('Observe', ['status', 'screenshot', 'inspect', 'chat_log', 'wait', 'find_entities', 'list_captures', 'screen_info']),
          ('Act (player input)', ['command', 'chat', 'look', 'hold_keys', 'press', 'hotbar', 'screen_click', 'screen_scroll', 'close_screen', 'release_inputs']),
          ('Stage & look', ['scene', 'restore', 'hud', 'window_size', 'props']),
          ('Director camera', ['director', 'camera_set', 'camera_look_at', 'camera_preview', 'camera_release', 'exit_camera']),
          ('Cinematic moves', ['camera_lock', 'camera_orbit', 'camera_pan', 'camera_rail', 'camera_follow', 'camera_dolly_zoom']),
          ('Drone', ['drone_fly', 'drone_control', 'drone_status']),
          ('Tripods & Camera Manager', ['tripod_place', 'tripod_ring', 'tripod_list', 'tripod_all', 'tripod_update', 'tripod_nudge',
                                        'tripod_set_from_view', 'tripod_thumbs', 'tripod_preview', 'tripod_edit', 'tripod_edit_finish',
                                        'tripod_view', 'tripod_remove']),
          ('Capture', ['screenshot', 'record', 'capture_orbit', 'capture_path', 'capture_program', 'tripod_shots', 'multicam']),
          ('Promo studio', ['compare_sheet', 'reel_stitch', 'shotlist_run']),
          ('Showcase Stages & testing', ['stage_build', 'stage_shoot', 'stage_clear', 'test_world', 'test_skin']),
          ('Paths', ['path_mark', 'path_save', 'path_get', 'path_list', 'path_delete', 'path_show']),
          ('Guides, inset & server relay', ['guide', 'inset', 'inset_snapshot', 'agent_inbox', 'agent_say', 'server_tools', 'server_call', 'server_events'])]
by = {t['name']: t for t in tools}
out = ['# Lensbridge 0.8.0-dev.14 tool reference for the NeoForge preview on Minecraft 26.4 and 26.4.1', '',
       f'*Generated from a running Lensbridge by `tools/gen_tool_reference.py` ({len(tools)} tools). Every tool is available over MCP '
       '(`tools/call`) and REST (`POST /api/<tool>` with the arguments as JSON).*', '']
seen = set()

def emit(n):
    t = by[n]
    out.extend([f'### `{n}`', '', t['description'], ''])
    props = t['inputSchema'].get('properties', {})
    req = set(t['inputSchema'].get('required', []))
    if props:
        out.extend(['| Argument | Type | Required | Notes |', '|---|---|---|---|'])
        for k, v in props.items():
            out.append(f"| `{k}` | {v.get('type', '')} | {'yes' if k in req else ''} | {v.get('description', '').replace('|', '/')} |")
        out.append('')

for title, names in GROUPS:
    out += [f'## {title}', '']
    for n in names:
        if n not in by or (n in seen and title != 'Capture'):
            continue
        seen.add(n)
        emit(n)
rest = [n for n in by if n not in seen]
if rest:
    out += ['## Other', '']
    for n in rest:
        emit(n)
open('docs/TOOLS.md', 'w').write('\n'.join(out) + '\n')
print('docs/TOOLS.md:', len(tools), 'tools')
